package com.xingtao.bootanimation;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    private static final int PICK = 41;
    private Uri selected;
    private TextView status;
    private Button build;
    private RadioGroup targetGroup;
    private String target = "Skyworth";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 28, 24, 24);
        root.setBackgroundColor(0xff10141d);

        TextView title = new TextView(this);
        title.setText("星桃开机动画模块制作器");
        title.setTextColor(0xffffffff); title.setTextSize(23);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("创维 T963 · Android 9 · Magisk\n\n先选择一个挂载功能：");
        info.setTextColor(0xffdce6f5); info.setTextSize(14);
        info.setPadding(12, 22, 12, 8);
        root.addView(info);

        targetGroup = new RadioGroup(this);
        targetGroup.setOrientation(RadioGroup.VERTICAL);
        RadioButton sky = new RadioButton(this);
        sky.setId(1001); sky.setText("创维开机动画\n/factory/atv/media/bootanimation_Skyworth.zip");
        sky.setTextColor(0xffffffff); targetGroup.addView(sky);
        RadioButton coo = new RadioButton(this);
        coo.setId(1002); coo.setText("酷开开机动画\n/factory/atv/media/bootanimation_Coocaa.zip");
        coo.setTextColor(0xffffffff); targetGroup.addView(coo);
        targetGroup.check(1001);
        targetGroup.setOnCheckedChangeListener((group, checkedId) -> target = checkedId == 1002 ? "Coocaa" : "Skyworth");
        root.addView(targetGroup);

        Button choose = new Button(this);
        choose.setText("选择 bootanimation.zip");
        choose.setAllCaps(false); root.addView(choose);
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("application/zip");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, PICK);
        });

        status = new TextView(this);
        status.setText("尚未选择动画文件");
        status.setTextColor(0xffc4cedd); status.setPadding(4, 18, 4, 18);
        root.addView(status);

        build = new Button(this);
        build.setText("生成所选功能的 Magisk 模块");
        build.setAllCaps(false); build.setEnabled(false); root.addView(build);
        build.setOnClickListener(v -> makeModule());

        TextView warning = new TextView(this);
        warning.setText("\n每次只生成一个目标的模块，不会同时挂载两个路径。生成的模块不会直接改写 /factory 分区。请先备份原动画。挂载路径及开机时序必须在实机验证。");
        warning.setTextColor(0xff98a5b8); warning.setTextSize(12);
        root.addView(warning);
        ScrollView scroll = new ScrollView(this); scroll.addView(root);
        setContentView(scroll);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != PICK || result != RESULT_OK || data == null) return;
        selected = data.getData();
        try { getContentResolver().takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        try {
            int frames = 0; boolean desc = false; long bytes = 0;
            try (ZipInputStream zin = new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(selected)))) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.equals("desc.txt")) desc = true;
                    if (n.matches("(?i)part[0-9]+/[^/]+\\.(png|jpg|jpeg)")) frames++;
                    if (!e.isDirectory()) { byte[] b = new byte[8192]; int k; while ((k=zin.read(b))>0) bytes += k; }
                }
            }
            status.setText("检查结果：\ndesc.txt：" + (desc ? "存在" : "缺失") +
                "\n动画帧：" + frames + "\n压缩包：" + displayName(selected) +
                "\n解压读取大小：" + human(bytes) + "\n\n当前功能：" + target);
            build.setEnabled(desc && frames > 0);
        } catch (Exception e) {
            status.setText("ZIP 读取失败：" + e.getMessage()); build.setEnabled(false);
        }
    }

    private String displayName(Uri u) {
        try (Cursor c=getContentResolver().query(u,null,null,null,null)) {
            if(c!=null && c.moveToFirst()){ int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if(i>=0)return c.getString(i); }
        } catch(Exception ignored) {}
        return "bootanimation.zip";
    }

    private void makeModule() {
        build.setEnabled(false);
        String fileName = target.equals("Coocaa") ? "bootanimation_Coocaa.zip" : "bootanimation_Skyworth.zip";
        String moduleId = target.equals("Coocaa") ? "xingtao_bootanimation_coocaa" : "xingtao_bootanimation_skyworth";
        String moduleName = target.equals("Coocaa") ? "星桃酷开开机动画挂载模块" : "星桃创维开机动画挂载模块";
        File out = new File(getExternalFilesDir(null), "XingTao_" + target + "_BootAnimation_Module.zip");
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(out)));
             InputStream anim = getContentResolver().openInputStream(selected)) {
            put(z,"module.prop","id="+moduleId+"\nname="+moduleName+"\nversion=1.0.1\nversionCode=2\nauthor=XingTao\ndescription=Systemless bind mount for "+target+" boot animation\n");
            put(z,"post-fs-data.sh",script(false, fileName, target));
            put(z,"service.sh",script(true, fileName, target));
            put(z,"uninstall.sh","#!/system/bin/sh\n# Bind mount disappears after reboot.\n");
            z.putNextEntry(new ZipEntry("files/" + fileName));
            byte[] buf=new byte[32768]; int n;
            while((n=anim.read(buf))>0) z.write(buf,0,n);
            z.closeEntry();
            status.setText("模块已生成（仅包含 " + target + " 功能）：\n"+out.getAbsolutePath()+"\n大小："+human(out.length())+
                "\n\n在 Magisk → 模块 → 从本地安装，选择此 ZIP，安装后重启。");
            Intent send=new Intent(Intent.ACTION_SEND); send.setType("application/zip");
            send.putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this,getPackageName()+".provider",out));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send,"保存或分享模块 ZIP"));
        } catch(Exception e) { status.setText("生成失败："+e.getMessage()); }
        finally { build.setEnabled(true); }
    }

    private void put(ZipOutputStream z,String name,String value)throws Exception {
        z.putNextEntry(new ZipEntry(name)); z.write(value.getBytes("UTF-8")); z.closeEntry();
    }

    private String script(boolean delayed, String fileName, String name) {
        String dst = "/factory/atv/media/" + fileName;
        String src = "$MODDIR/files/" + fileName;
        String backupName = name.equals("Coocaa") ? "original_Coocaa.zip" : "original_Skyworth.zip";
        String head = "#!/system/bin/sh\nMODDIR=$(dirname \"$0\")\nSRC=\"" + src + "\"\nDST=\"" + dst + "\"\n" +
            "BACKUP=/data/adb/XingTaoBootAnimation/" + backupName + "\nLOG=/data/adb/XingTaoBootAnimation.log\n" +
            "mkdir -p /data/adb/XingTaoBootAnimation\n";
        String wait = delayed ? "sleep 8\n" : "";
        return head + wait +
            "i=0\nwhile [ ! -d /factory/atv/media ] && [ $i -lt 50 ]; do sleep 1; i=$((i+1)); done\n" +
            "if [ ! -d /factory/atv/media ]; then echo '[XingTao] factory path unavailable' >> \"$LOG\"; exit 0; fi\n" +
            "if [ ! -f \"$SRC\" ]; then echo '[XingTao] module source missing' >> \"$LOG\"; exit 0; fi\n" +
            "if [ -f \"$DST\" ] && [ ! -s \"$BACKUP\" ]; then cp -p \"$DST\" \"$BACKUP\" 2>> \"$LOG\"; fi\n" +
            "[ -e \"$DST\" ] || touch \"$DST\"\n" +
            "mount -o bind \"$SRC\" \"$DST\" 2>> \"$LOG\"\n" +
            "if [ $? -eq 0 ]; then echo '[XingTao] " + name + " bind mount OK' >> \"$LOG\"; else echo '[XingTao] " + name + " bind mount FAILED' >> \"$LOG\"; fi\n";
    }

    private String human(long n) { return n<1024?n+" B":n<1048576?String.format(Locale.US,"%.1f KB",n/1024.0):String.format(Locale.US,"%.2f MB",n/1048576.0); }
}
