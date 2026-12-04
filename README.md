# SolisReel（曜影）

基于 Rust 共享核心（`solis-core`）打造的跨平台个人影音播放器，同时支持 **Windows 桌面端（Tauri 2 + libmpv）** 与 **Android 移动端（Kotlin + Jetpack Compose + Media3）**。

## 核心特性

- **跨平台统一架构**：Rust 共享核心 `crates/solis-core` 统一负责配置存储、多源并发搜索、直播列表解析（M3U/M3U8/TXT）、本地 HTTP 缓冲中继、运行日志缓冲与 JSON 配置备份/恢复；通过 `crates/solis-android-jni` 向 Android 提供原生 JNI 桥接。
- **Windows 桌面端（4K 高刷影院体验）**：基于 Tauri 2 + 原生 `libmpv`，支持 4K 高刷新率平滑渲染、多画面比例切换、外挂字幕、快捷键与片头/片尾自动跳过，以及独立插件运行时桥接。
- **Android 移动端（单手友好与完整手势播放）**：基于 Jetpack Compose + Material 3 + Media3 ExoPlayer，支持三引擎插件桥接（JVM / Chaquopy Python 3.11 / 无头 WebView V8 JS）、首页并排线路切换与快捷搜索、分类触底自动分页加载、全屏详情页与自适应选集、多源并发搜索与相关性排序、直播频道播放、历史与收藏双标签管理。
- **手机端手势与防误触播放器**：支持双击暂停/继续、长按临时 2.0x 倍速、左右滑动进度调节、左侧亮度/右侧音量调节（带顶部/底部与两侧防误触安全区）、分辨率自适应横竖屏全屏、播放屏幕常亮、锁屏防误触、中文快捷控制栏与自动连播下一集。
- **完善的设置与数据管理**：支持深色/浅色主题与字号/海报列数实时调整、全部偏好持久化记忆、分组式订阅管理（重命名/整组删除/单源开关）、配置一键备份与本地文件恢复、运行日志与崩溃堆栈一键导出到 `Download/SolisReel`、缓存体积统计与清理。

## 仓库目录结构

| 目录路径 | 职责说明 |
| --- | --- |
| `crates/solis-core` | Rust 共享核心库，负责配置管理、多源并发搜索、直播列表解析（M3U/M3U8/TXT）、本地 HTTP 缓冲中继、运行日志缓冲与 JSON 配置备份/恢复。 |
| `crates/solis-android-jni` | Android 原生 JNI 桥接层，将 `solis-core` 核心能力暴露给 Kotlin 层调用。 |
| `apps/desktop` | Windows 桌面端应用，基于 Tauri 2 与原生 `libmpv` 实现 4K 高刷视频渲染及桌面端交互界面。 |
| `apps/android` | Android 移动端应用，基于 Kotlin + Jetpack Compose + Material 3 + Media3 ExoPlayer 构建。 |
| `runtimes` | 插件运行时与桥接环境相关组件，支撑桌面端与移动端的扩展脚本执行。 |
| `.github/workflows` | GitHub Actions 自动化构建与发布工作流配置。 |

## 本地编译与 CI 构建说明

### Windows 桌面端

```powershell
cargo build --release -p solis-reel
```

### Android 移动端

使用 `cargo-ndk` 编译 Rust 原生动态库，并通过 Gradle 构建 Debug APK：

```bash
cargo ndk -t arm64-v8a -o apps/android/app/src/main/jniLibs build --release -p solis-android-jni
gradle -p apps/android assembleDebug
```

### GitHub Actions 自动化构建

仓库 `.github/workflows` 中配置了以下自动化构建工作流：

- **`Build Windows Portable`**：自动编译并打包 Windows 桌面端便携版产物。
- **`Build Android APK`**：自动编译 Rust JNI 动态库并构建 Android 端 APK 安装包。

## 免责声明

本项目仅为本地跨平台媒体播放与接口管理工具，不内置或提供任何第三方媒体资源内容。
