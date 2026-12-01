# SolisReel（曜影）

专为 **4K 240Hz OLED 显示器** 优化的极简个人影视播放器（Rust + Tauri 2 + 原生 `libmpv`）。

## 核心特性

1. **4K 240Hz OLED 零撕裂运动平滑**
   - 动态加载同目录 `libmpv-2.dll`（零编译期 `clang` / `libmpv-sys` 依赖），默认开启 `vo=gpu-next` + `gpu-api=d3d11` + `hwdec=auto-safe`。
   - 原生启用 `video-sync=display-resample` + `interpolation=yes` + `tscale=oversample`，彻底消除 25fps/24fps 剧集在 0.03ms OLED 高刷屏上的顿挫感，支持播放页与设置页一键实时切换。
   - 优先通过 Win32 原生嵌入式子窗口 `HWND`（`--wid`）将视频嵌在主窗口内，上方叠加透明毛玻璃控制栏与右侧播控抽屉，同时支持在设置中切回独立原生窗口模式。
   - 原生支持 `volume-max=200`（0%–200% 音量）、0.75×–2.0× 倍速、音轨/字幕切换、片头跳过与片尾自动连播。

2. **8MB 首段 + 32MB 双片预读本机 HTTP 中继 (`solis-core/src/relay.rs`)**
   - 针对夸克等网盘单连接限速痛点，Axum 本机中继自动将首段 Range 夹取为 **8MB** 实现秒开，后续分段拉取 **32MB**，并在后台异步维护最多 **2 片（64MB）LRU 内存预读缓存**；切集/停止时立即释放全部缓存。
   - 实时统计 3 秒滑动窗口网速（`MB/s`）与预读命中次数，并在播放页「发烧级参数胶囊」实时显示。

3. **纯净共享内核架构（Monorepo）**
   - `crates/solis-core`：纯 Rust 核心库，零 Tauri / Win32 依赖，后续可直接编译为 Android `.so` 供 Kotlin + Jetpack Compose + Media3 复用。
   - `apps/desktop/src-tauri`：Tauri 2 Windows 宿主与 `libloading` 原生 `libmpv` 绑定。
   - `apps/desktop/ui`：OLED 真黑 (`#090A0E`) + 曜影金 (`#F5B951`) / 极简浅色 (`#F4F6F9`) 四合一极简影院界面。

## 本地编译与运行

```powershell
# 运行单元测试
cargo test --workspace

# 编译 Release 版本
cargo build --release -p solis-reel

# 启动（如缺失 libmpv-2.dll 可在界面点击「一键自动安装 libmpv」）
.\target\release\SolisReel.exe

# 运行命令行端到端自检（验证 libmpv + 8MB/32MB 中继 + 公开流解码遥测）
.\target\release\SolisReel.exe --verify
```
