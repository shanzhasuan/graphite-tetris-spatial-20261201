# 石墨方块 Graphite Tetris

一个使用 PICO Spatial SDK 6.2.8 的单机方块消除游戏。10×20 棋盘、七种方块、七袋随机、旋转、下移、消行、等级、暂停和本地最高纪录，配有立体倒角方块与原生 SpatialUI 操作台。

棋盘和操作区统一放大为初始尺寸的 1.5 倍。首个 VibeLab 版本为 `V1.0.0`，Android 包名为 `com.example.graphitetetris.p12d60101`。

构建需要 JDK 17、Android SDK 35，使用随项目提交的 Gradle 8.13 包装器：

```powershell
.\gradlew.bat assembleRelease --no-daemon
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

Release APK 由 `app/build/outputs/apk/release/` 产出，发布签名由平台负责。真机开发验证使用同源 Debug APK。外部依赖通过 Google Maven、Maven Central 和 PICO 官方公开 Volcengine Maven 获取。

应用运行时需要的模型、Editor 场景 bundle 和 scenes.json 均已预打包在 `app/src/main/assets/`，构建无需 Node 或 Spatial Editor。根目录发布截图 `assets/` 与本地发布状态不提交到源码仓库。

规则参考：

- https://tetris.com/how-to-play-tetris
- https://tetris.com/play-tetris

这是一个独立的方块消除游戏实现。
