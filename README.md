# 星桃开机动画模块制作器

面向创维 T963 / Android 9 的开机动画 Magisk 模块生成器。

## 两个独立功能

应用中先选择一个目标，再导入 bootanimation.zip 并生成模块。每次只生成所选目标的模块，不会同时挂载两个路径。

- **创维开机动画**：挂载到 `/factory/atv/media/bootanimation_Skyworth.zip`
- **酷开开机动画**：挂载到 `/factory/atv/media/bootanimation_Coocaa.zip`

两个功能使用不同的 Magisk 模块 ID，可分别安装和管理。每个模块只携带对应目标的动画文件，并分别备份对应原文件到 `/data/adb/XingTaoBootAnimation/original_Skyworth.zip` 或 `original_Coocaa.zip`。

## 构建

需要 JDK 17、Android SDK 35 和 Gradle 8.9：

```bash
gradle assembleDebug
```

APK：`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions 可手动运行 Build Android APK，下载 APK artifact。

## 使用

1. 安装 APK。
2. 先选择“创维开机动画”或“酷开开机动画”。
3. 选择有效的 bootanimation.zip。
4. 生成对应 Magisk 模块 ZIP。
5. 在 Magisk → 模块 → 从本地安装中选择 ZIP，安装后重启。
6. 如果还要另一个目标，回到应用重新选择另一个功能，再生成并安装另一个模块。

## 重要

此项目尚未在创维 T963 实机验证。必须确认系统实际使用对应路径，且 /factory 在启动阶段可用。模块不会直接覆盖原始分区文件。日志：`/data/adb/XingTaoBootAnimation.log`。
