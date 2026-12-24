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
        info.setText("创维 T963 · Android 9 · Magisk\n\n挂载目标（同一动画同时挂载到两个位置）：\n/factory/atv/media/bootanimation_Skyworth.zip\n/factory/atv/media/bootanimation_Coocaa.zip");
        info.setTextColor(0xffdce6f5); info.setTextSize(14);
        info.setPadding(12, 22, 12, 22);
        root.addView(info);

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
        build.setText("生成 Magisk 模块 ZIP");
        build.setAllCaps(false); build.setEnabled(false); root.addView(build);
        build.setOnClickListener(v -> makeModule());

        TextView warning = new TextView(this);
        warning.setText("\n生成的模块不会直接改写 /factory 分区。请先备份原动画。此路径及开机挂载时序必须在实机验证。");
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
                "\n解压读取大小：" + human(bytes));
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
        try {
            File out = new File(getExternalFilesDir(null), "XingTao_BootAnimation_Module.zip");
            try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(out)));
                 InputStream anim = getContentResolver().openInputStream(selected)) {
                put(z,"module.prop","id=xingtao_bootanimation\nname=星桃开机动画挂载模块\nversion=1.0.0\nversionCode=1\nauthor=XingTao\ndescription=Systemless bind mount for Skyworth boot animation\n");
                put(z,"post-fs-data.sh",script(false));
                put(z,"service.sh",script(true));
                put(z,"uninstall.sh","#!/system/bin/sh\n# Bind mount is removed on reboot after module uninstall.\n");
                byte[] buf=new byte[32768]; int n;
                z.putNextEntry(new ZipEntry("files/bootanimation_Skyworth.zip"));
                while((n=anim.read(buf))>0) z.write(buf,0,n);
                z.closeEntry();
                try (InputStream anim2 = getContentResolver().openInputStream(selected)) {
                    z.putNextEntry(new ZipEntry("files/bootanimation_Coocaa.zip"));
                    while((n=anim2.read(buf))>0) z.write(buf,0,n);
                    z.closeEntry();
                }
            }
            status.setText("模块已生成：\n"+out.getAbsolutePath()+"\n大小："+human(out.length())+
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
    private String script(boolean delayed) {
        String head="#!/system/bin/sh\\nMODDIR=\\u0024{0%/*}\\n"+
            "SRC_SKY=\\u0022\\u0024MODDIR/files/bootanimation_Skyworth.zip\\u0022\\n"+
            "SRC_COO=\\u0022\\u0024MODDIR/files/bootanimation_Coocaa.zip\\u0022\\n"+
            "DST_SKY=/factory/atv/media/bootanimation_Skyworth.zip\\n"+
            "DST_COO=/factory/atv/media/bootanimation_Coocaa.zip\\n"+
            "BACKUP=/data/adb/XingTaoBootAnimation\\nLOG=/data/adb/XingTaoBootAnimation.log\\n"+
            "mkdir -p \\u0024BACKUP\\n";
        String wait=delayed ? "sleep 8\\n" : "";
        return head+wait+
            "i=0\\nwhile [ ! -d /factory/atv/media ] && [ \\u0024i -lt 50 ]; do sleep 1; i=\\u0024((i+1)); done\\n"+
            "if [ ! -d /factory/atv/media ]; then echo '[XingTao] factory path unavailable' >> \\u0024LOG; exit 0; fi\\n"+
            "mount_one() { SRC=\\u00241; DST=\\u00242; NAME=\\u00243; [ -f \\u0024SRC ] || { echo \\u0022[XingTao] source missing: \\u0024SRC\\u0022 >> \\u0024LOG; return 1; }; "+
            "[ -f \\u0024DST ] && [ ! -s \\u0024BACKUP/original_\\u0024NAME.zip ] && cp -p \\u0024DST \\u0024BACKUP/original_\\u0024NAME.zip 2>> \\u0024LOG; "+
            "[ -e \\u0024DST ] || touch \\u0024DST; mount -o bind \\u0024SRC \\u0024DST 2>> \\u0024LOG; "+
            "if [ \\u0024? -eq 0 ]; then echo \\u0022[XingTao] \\u0024NAME bind mount OK\\u0022 >> \\u0024LOG; else echo \\u0022[XingTao] \\u0024NAME bind mount FAILED\\u0022 >> \\u0024LOG; fi; }\\n"+
            "mount_one \\u0024SRC_SKY \\u0024DST_SKY Skyworth\\n"+
            "mount_one \\u0024SRC_COO \\u0024DST_COO Coocaa\\n";
    }
    private String human(long n) { return n<1024?n+" B":n<1048576?String.format(Locale.US,"%.1f KB",n/1024.0):String.format(Locale.US,"%.2f MB",n/1048576.0); }
}
