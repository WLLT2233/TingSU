# TingSu

<img src="manager/app/src/main/res/drawable-nodpi/ic_launcher_foreground.jpg" width="106" alt="TingSu 猫咪应用图标">

[English](docs/README.md) · [下载正式版](https://github.com/WLLT2233/TingSU/releases/latest) · [所有发行](https://github.com/WLLT2233/TingSU/releases)

TingSu 是基于 [KernelSU](https://github.com/tiann/KernelSU) 的 Android Root 管理器，应用包名为 `ft.ting`。管理器主页同时显示 TingSu 和对应的上游 KernelSU 版本。

## 管理器

- 管理超级用户、应用配置、模块和元模块。
- 支持 Miuix、COUI、Material 三套界面，默认使用 Miuix。横屏时可在侧边、顶部和底部间切换导航；宽屏外观设置并排显示实时预览，模块列表可显示两列。
- 支持横竖屏壁纸、裁切、模糊、亮度、对比度和饱和度。主页布局、信息卡、贴纸、标题图片、文字和应用字体可在外观设置中自定义。
- 「设置 → 主题 → 主题库」可保存多套外观、实时预览、切换，以及导入、导出和分享 `.tingsutheme` 主题包。主题包只包含支持的外观设置和图片，不包含 Root 授权、模块或字体文件。
- 模块作者可在 `module.prop` 中声明本地卡片背景，例如 `banner=assets/cover.webp`。支持同一模块目录下的 PNG、JPEG 和 WebP；缺失或无效时回退为普通卡片。
- 外观设置的横屏和竖屏壁纸各有在线入口，可以预览随机图片、换一张或应用到指定方向。
- 在主页切换到 TingBridge，可通过已授权的 Root、无线调试或电脑 USB ADB 启动服务。应用可以单次授权或持续授权，Root 和 ADB 分开记录。切回 SU 页面时服务继续运行。
- 在主页切换到「内置扩展」，可启用内置 NyaZygisk 和内置 Sui。NyaZygisk 内置 Zygote 注入，无需另装 Zygisk 模块；Sui 在 Zygisk 可用后提供兼容 `Sui.init()` 的 Shizuku API 后端。两者默认关闭，启用 Sui 后需重启生效。
- 第三方应用可通过 TingBridge 的 Shizuku Provider 连接；只调用 `Sui.init()` 的应用可使用内置 Sui 后端。依赖官方 Shizuku 包名的客户端仍需对应的官方服务。

## 下载与兼容性

在 [正式版](https://github.com/WLLT2233/TingSU/releases/latest) 下载签名的 TingSu APK。覆盖升级使用同为 `ft.ting` 且签名一致的安装包。安装方式参考 [KernelSU 安装指南](https://kernelsu.org/zh_CN/guide/installation.html)。

正式 APK 内嵌 ARM64 和 x86_64 的 18 个 LKM，覆盖下表的 9 组 KMI。选择模块时以设备实际内核的 KMI 为准。

| Android 内核分支 | LKM |
| --- | --- |
| Android 12 | `android12-5.10` |
| Android 13 | `android13-5.10`、`android13-5.15` |
| Android 14 | `android14-5.15`、`android14-6.1` |
| Android 15 | `android15-6.6` |
| Android 16 | `android16-6.12` |
| Android 17 | `android17-6.18-kg5`、`android17-6.18-kg6` |

发布页也提供独立 LKM、8 个平台的 `ksud`、ARM64 / x86_64 / RISC-V 的 `ksuinit`、R8 映射和 `SHA256SUMS`。RISC-V 在此矩阵中提供用户空间组件。内嵌的 `ksud` 携带 ARM64、x86_64 与 RISC-V 的内置 NyaZygisk 载荷，以及 ARM64 与 x86_64 的内置 Sui 载荷；Sui 暂不提供 RISC-V 载荷。

## 本地构建

Windows 本地 ARM64 预览使用完整 Git 克隆、PowerShell 7、Python 3、JDK 21、Android SDK 平台 37.2、Build Tools 37.0.0、NDK `30.0.16248370`、CMake 3.22.1 和带 `aarch64-linux-android` 目标的 Rust 工具链。在仓库根目录运行。

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -Test
```

脚本编译并嵌入 ARM64 `ksud`，将调试 APK 和校验文件写入 `dist/`。需要内嵌 LKM 的本地调试包时，使用同一调试签名证书在 Linux Docker 环境运行 [LKM 构建脚本](scripts/build-lkm.sh)，然后用 `-LkmArtifacts <产物目录>` 重新运行预览脚本。这一步还需要 NDK `29.0.14206865` 构建 `ksuinit`。内置 NyaZygisk 与 Sui 载荷分别来自 `external/NyaZygisk` 和 `userspace/sui`，在运行预览脚本前用各自的 `zipRelease` 产物通过 `scripts/package_nyazygisk.py` 或 `userspace/sui/package.py` 放入 `userspace/ksud/bin/<arch>/`；Android 工作流会自动完成这一步。

## 上游与发布

开发和正式发布使用 `main`。首次同步时添加 `upstream`，然后检查合入内容。

```bash
git switch main
git remote add upstream https://github.com/tiann/KernelSU.git
git fetch upstream
git log --oneline main..upstream/main
git merge upstream/main
```

合入后更新 [上游版本记录](kernel/KERNELSU_BASE_VERSION)。版本名使用实际合入的上游提交运行 `git describe --tags --always` 取得，括号内的数字为上游提交数加 30000。

- 版本格式为 `v0.0.3-016-<12 位 Git 提交号>`，起点为 `v0.0.1-001`。正式版递增前三段，按十进制进位，例如 `v0.0.9 → v0.1.0` 与 `v0.9.9 → v1.0.0`。测试版和正式版共用递增的发行序号。
- 测试版先拉取标签，再用 `python scripts/tingsu_version.py --test-tag` 生成标签并推送。下载对应 Actions 运行中的 `manager` 产物。
- 正式版先拉取标签，用 `python scripts/tingsu_version.py` 得到新标签并推送，也可以在 `main` 手动运行 **Publish TingSu** 并选择 `stable`。每次公开发布前，在 `docs/releases/` 提交以版本和流水号命名的中英双语说明，例如 `v0.0.3-016.md`。
- Actions 使用 `KEYSTORE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD` 签名，完成内嵌产物与上传文件的校验后才公开 Release。

## 鸣谢与许可

- [KernelSU](https://github.com/tiann/KernelSU) 提供内核、用户空间和管理器的上游基础。
- [FinaSU](https://github.com/LyraVoid/FinaSU) 提供主页布局、标题图片、字体自定义和本地构建参考。
- [Shizuku](https://github.com/RikkaApps/Shizuku) 和 [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) 提供 TingBridge 的服务端和客户端协议。[Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) 提供无线 ADB 配对和传输代码。服务端和 ADB 衍生代码遵循 [Apache 2.0](manager/app/src/main/assets/licenses/shizuku.txt)。
- [Sui](https://github.com/XiaoTong6666/Sui) 和 [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) 提供内置 Sui 的 Shizuku API 后端（分别为 GPL-3.0 与 MIT，见 [sui.txt](manager/app/src/main/assets/licenses/sui.txt) 与 [shizuku-api.txt](manager/app/src/main/assets/licenses/shizuku-api.txt)）；[RikkaApps/Sui](https://github.com/RikkaApps/Sui) 为 Shizuku 生态的参考。
- [NyaZygisk](https://github.com/HSSkyBoy/NyaZygisk) 提供内置 Zygisk 实现，许可证为 GPL-3.0，见 [nyazygisk.txt](manager/app/src/main/assets/licenses/nyazygisk.txt)。其内置的 LSPlt、Dobby、riscv64-inline-hook、bhook 与 YukiPLT 依赖保留各自许可。
- [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) 提供背景裁切、换肤过渡、壁纸调色和模块 Banner 参考。
- [LoliAPI](https://www.loliapi.com/docs/acg/) 提供在线壁纸图片。
- [MMRL](https://github.com/MMRLApp/MMRL) 的标签组件是模块下载体积标签的强调色参考，[仓库格式](https://github.com/MMRLApp/MMRL/blob/master/docs/REPO-JSON.md)也是模块生态的参考。TingSu 的在线模块仓库目前使用 KernelSU 的 Registry API。
- [7kimisu](https://github.com/hartgerinktarcila-design/7kimisu) 提供多 KMI 构建和打包参考。
- [COUI](https://github.com/suqi8/coui) 和 [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) 提供 Compose 组件。
- [Kernel-Assisted Superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/) 是 KernelSU 的灵感来源。
- [Magisk](https://github.com/topjohnwu/Magisk) 提供 Root 工具箱参考。
- [genuine](https://github.com/brevent/genuine/) 提供 APK v2 签名验证参考。
- [Diamorphine](https://github.com/m0nad/Diamorphine) 是 KernelSU 原项目的致谢之一。

`kernel/` 和 `uapi/` 使用 GPL-2.0-only，`uapi/` 头文件带 Linux-syscall-note，其余部分使用 GPL-3.0-or-later。参见 [LICENSE](LICENSE) 和 [安全反馈](SECURITY.md)。
