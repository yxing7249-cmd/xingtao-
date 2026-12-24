# 星桃开机动画模块制作器

面向创维 T963 / Android 9 的开机动画 Magisk 模块生成器。

## 功能
- 通过系统文件选择器导入 bootanimation.zip
- 检查 desc.txt 和 part* 动画帧
- 生成 Magisk 模块 ZIP
- 模块尝试将动画 bind mount 到：
  /factory/atv/media/bootanimation_Skyworth.zip\n  /factory/atv/media/bootanimation_Coocaa.zip
- 首次挂载时分别备份两个原目标文件到 /data/adb/XingTaoBootAnimation/original_Skyworth.zip 和 original_Coocaa.zip
- 禁用或卸载模块并重启后，bind mount 随重启消失

## 构建
需要 JDK 17、Android SDK 35 和 Gradle 8.9：
```bash
gradle assembleDebug
```
APK：app/build/outputs/apk/debug/app-debug.apk

GitHub Actions 可手动运行 Build Android APK，下载 APK artifact。

## 使用
1. 安装 APK 并选择有效 bootanimation.zip。
2. 生成模块 ZIP。
3. 在 Magisk → 模块 → 从本地安装中选择模块 ZIP。
4. 重启验证。

## 重要
此项目尚未在创维 T963 实机验证。必须确认系统实际使用指定路径，且 /factory 在启动阶段可用。模块不会直接覆盖原始分区文件。日志：/data/adb/XingTaoBootAnimation.log。
