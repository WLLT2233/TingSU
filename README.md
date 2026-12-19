# TingSu

<img align="right" src="manager/app/src/main/res/drawable-nodpi/ic_launcher_foreground.jpg" width="128" alt="TingSu 猫咪应用图标">

**简体中文** · [English](docs/README.md)

TingSu 是基于 [KernelSU](https://github.com/tiann/KernelSU) 的 Android Root 方案，包含内核组件、用户空间工具和可自定义的管理器。管理器包名为 `ft.ting`，主页同时显示 TingSu 版本和 KernelSU 基线。

[![最新正式版](https://img.shields.io/github/v/release/WLLT2233/TingSU?label=Release&logo=github)](https://github.com/WLLT2233/TingSU/releases/latest)
[![发行工作流](https://github.com/WLLT2233/TingSU/actions/workflows/release.yml/badge.svg)](https://github.com/WLLT2233/TingSU/actions/workflows/release.yml)
[![开源许可](https://img.shields.io/badge/License-GPLv2%20%2F%20GPLv3-orange?logo=gnu)](LICENSE)

[下载管理器](https://github.com/WLLT2233/TingSU/releases/latest) · [所有发行](https://github.com/WLLT2233/TingSU/releases) · [安全反馈](SECURITY.md)

> 从 `v1.0.0` 起维护新版，`v0.x` 已停止维护。旧版用户请从发布页手动下载新 APK 一次；同包名、同正式签名可以直接覆盖安装。

## 主要功能

1. **Root 与模块管理**：管理超级用户授权、应用配置、模块和元模块，支持在确认队列中核对 ZIP 后批量安装。
2. **三套管理器界面**：Miuix、COUI 17 和 Material 3 Expressive，支持折叠式标题、横屏导航、宽屏双列模块列表和实时外观预览。双栏文件管理器随主题切换工具栏和控件。
3. **外观与主题库**：提供六套主页预设和自定义画布。在「设置 → 外观 → 主页」选中「自定义」后点「编辑布局」，拖动组件可移动，拖任一角可调整大小。组件不吸附到格子；保存后不会显示编辑框，横竖屏分别记忆。支持壁纸、字体和 `.tingsutheme` 主题包。
4. **内置扩展**：可按需启用 NyaZygisk 和 Sui，也可通过 TingBridge 为兼容应用提供 Shizuku API。
5. **双栏文件管理器**：主导航常驻「文件」，无需 Root。左右栏各有路径和前进、后退历史，支持书签、排序、隐藏文件、目录内筛选和共享存储子目录搜索。可多选复制、剪切、粘贴和删除，也能直接传到另一栏。内置图片预览、文本编辑、ZIP 浏览／压缩／解压、SHA-256 校验、权限和所有者查看与修改；APK 安装及脚本执行需要手动确认。

在「文件」左上角可以切换共享存储、Root 和 Shizuku。共享存储需在 Android 设置中授予「所有文件访问」；Root 和 Shizuku 不会自动授予，能访问哪些目录仍取决于实际身份和设备。粘贴、重命名不会主动覆盖同名目标，永久删除前会提示确认。

## 兼容性

- 管理器要求 Android 12 或更新版本。能安装管理器不代表设备内核支持 Root；使用 LKM 时需要匹配内核 KMI 和 CPU 架构。
- 正式 APK 内嵌 ARM64 和 x86_64 的 18 个 LKM，覆盖下表的 9 组 KMI；发布页也提供独立 LKM。

| Android 内核分支 | KMI |
| --- | --- |
| Android 12 | `android12-5.10` |
| Android 13 | `android13-5.10`、`android13-5.15` |
| Android 14 | `android14-5.15`、`android14-6.1` |
| Android 15 | `android15-6.6` |
| Android 16 | `android16-6.12` |
| Android 17 | `android17-6.18-kg5`、`android17-6.18-kg6` |

| Android 产物 | ARM64 | x86_64 | RISC-V |
| --- | --- | --- | --- |
| 内嵌和独立 LKM | ✓ | ✓ | — |
| `ksud`、`ksuinit` | ✓ | ✓ | ✓ |
| 内置 NyaZygisk | ✓ | ✓ | ✓ |
| 内置 Sui | ✓ | ✓ | — |

独立 `ksud` 还提供 Linux musl 和 macOS 的 ARM64 / x86_64 版本，以及 Windows x86_64 版本。发布页附有 R8 映射和 SHA-256 校验清单。

## 下载、安装与更新

1. 从[正式发布页](https://github.com/WLLT2233/TingSU/releases/latest)下载签名的 `TingSu_…-release.apk`。可用 `SHA256SUMS` 校验文件；同包名、同签名的 APK 可以覆盖升级。
2. 首次安装 Root 时，按设备选择内核安装方式，参见 [KernelSU 安装指南](https://kernelsu.org/zh_CN/guide/installation.html)。安装完成并重启后，在管理器首页确认运行状态。
3. 管理器提示有新版本时，点开说明并手动点「下载 APK」。应用内显示进度并校验下载结果；下载完成后点「安装更新」，在 Android 安装界面确认。也可以从 GitHub 发布页手动下载。不会自动下载或安装。

### TingBridge、NyaZygisk 和 Sui

- **TingBridge** 在主页右上角切换到独立的 Shizuku 页。设备主用户可通过已授权的 Root、无线调试或电脑 USB ADB 启动。兼容应用支持单次或持续授权；Root 与 ADB 分开记录授权，切回 SU 页面时服务继续运行。
- **内置 NyaZygisk** 默认关闭。在「设置」的「内核扩展」分组打开「内置扩展」启用，重启后查看注入状态。检测会区分开关配置、独立提供者、监控进程和实际注入状态。
- **内置 Sui** 默认关闭，需要可用的 Zygisk 提供者。启用并重启后，在同一页确认桥接状态。调用 `Sui.init()` 的应用可使用内置 Shizuku API 后端；依赖官方 Shizuku 包名的客户端仍需对应的官方服务。

普通文件浏览只需在 Android 设置中授权一次「所有文件访问」，之后不再调用系统目录选择器。该权限不等于 Root；受保护路径是否可读，取决于已授权的 Root 或 Shizuku 服务的实际身份。

## 常见问题

- **管理器能打开，但显示未安装？** 检查是否已安装并启动对应的内核或 LKM，以及 KMI 和架构是否匹配。安装 APK 不会自动获取 Root。
- **无法覆盖安装？** 对照当前应用与下载包的包名和签名。调试包、其他分支的包或不同签名的 APK 不能直接覆盖。
- **旧版没有提示 `v1.0.0` 更新？** 旧版管理器不识别新发行标签。请从[正式发布页](https://github.com/WLLT2233/TingSU/releases/latest)手动下载新 APK 并安装一次。

## 本地构建

Windows 本地 ARM64 预览使用完整 Git 克隆、PowerShell 7、Python 3、JDK 21、Android SDK 平台 37.2、Build Tools 37.0.0、NDK `30.0.16248370`、CMake 3.22.1 和带 `aarch64-linux-android` 目标的 Rust 工具链。在仓库根目录运行。

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -Test
```

脚本编译并嵌入 ARM64 `ksud`，将调试 APK 和校验文件写入 `dist/`。需要内嵌 LKM 时，用同一调试签名证书在 Linux Docker 环境运行 [LKM 构建脚本](scripts/build-lkm.sh)，然后用 `-LkmArtifacts <产物目录>` 重跑预览脚本。构建 `ksuinit` 还需要 NDK `29.0.14206865`。

如需测试内置扩展，先在 [NyaZygisk](external/NyaZygisk/UPSTREAM.md) 和 [Sui](userspace/sui/UPSTREAM.md) 子项目中构建 `zipRelease`，再用 [NyaZygisk 打包脚本](scripts/package_nyazygisk.py) 和 [Sui 打包脚本](userspace/sui/package.py) 将载荷放到 `userspace/ksud/bin/<arch>/`。正式 Android 构建由 GitHub Actions 自动准备载荷。

## 上游与发布

GitHub Actions 每次构建都会获取 Sui 和 NyaZygisk 各自的上游 `main`，并按该提交记录的版本同步子模块。构建通过三方合并保留 TingSU 改动。发生冲突时，该组件自动使用仓库内版本继续构建。Actions 摘要和发布说明会记录回退组件、提交和冲突路径。发行附件 `*-source-update.zip` 记录实际使用的源码提交，以及可应用到本次 TingSU 提交的 `vendor.patch`。使用仓库内版本时补丁为空。

开发和正式发布使用 `main`。首次同步时添加 `upstream`，然后检查合入内容。

```bash
git switch main
git remote add upstream https://github.com/tiann/KernelSU.git
git fetch upstream
git log --oneline main..upstream/main
git merge upstream/main
```

合入后更新 [上游版本记录](kernel/KERNELSU_BASE_VERSION)。版本名使用实际合入的上游提交运行 `git describe --tags --always` 取得，括号内的数字为上游提交数加 30000。

- 版本格式为 `v1.0.0-21-<Git 默认短提交号>`。APK 版本名、文件名、发行标签和内核模块用同一版本。流水号继承旧版计数，不再在前面补零。测试版和正式版仍共用流水号；正式版的前三段按十进制进位。
- Beta 测试版在 `main` 或 `dev` 手动运行 **Publish TingSu** 并选择 `test`。Beta 保留当前正式版的前三段，只递增流水号。Beta 和正式版共用包名 `ft.ting`，同签名且新版本号更高时可覆盖安装；已发布的 Beta 26（`ft.ting.su`）是例外，切回原包名请手动下载，Beta 26 的独立应用数据不会迁移。使用 Root 管理功能时，应搭配适合设备的内核或 LKM。签名后的 `TingSu_…-beta.apk` 从 GitHub 预发行页下载，不会替换 GitHub 上的「最新正式版」。推送 `test/` 标签仅构建 Actions 产物，不公开发布。
- Beta 的中英双语说明只写相对上一个公开发行的增量；不重复前几版的条目。不公开的构建、失败的任务和仅存在的标签不作为说明基线。正式版再汇总上一公开正式版之后的全部改动。
- 正式版默认检查 Release，独立 Beta 包默认检查 Beta；可在「设置 → 应用更新渠道」切换。返回主页即可重新检查，下载和安装仍需手动确认。切换渠道不会自动降级，目标版本号更高时才会提示。
- 正式版先拉取标签，用 `python scripts/tingsu_version.py` 得到新标签并推送，也可以在 `main` 手动运行 **Publish TingSu** 并选择 `stable`。发布前在 [docs/releases](docs/releases) 提交以版本和流水号命名的中英双语说明，例如 `v1.0.0-21.md`。以上一个公开正式版为基线，按功能、修复、兼容性和构建变化逐项记录本次累计变更。
- Actions 使用 `KEYSTORE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD` 签名，完成内嵌产物与上传文件的校验后才公开 Release。

## 鸣谢与许可

- [KernelSU](https://github.com/tiann/KernelSU) 提供内核、用户空间和管理器的上游基础。
- [FinaSU](https://github.com/LyraVoid/FinaSU) 提供内置 Sui 的安装、权限注册和守护流程，以及主页布局、字体自定义和本地构建参考。
- [Shizuku](https://github.com/RikkaApps/Shizuku) 和 [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) 提供 TingBridge 的服务端和客户端协议。[Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) 提供无线 ADB 配对和传输代码。服务端和 ADB 衍生代码遵循 [Apache 2.0](manager/app/src/main/assets/licenses/shizuku.txt)。
- [Sui](https://github.com/XiaoTong6666/Sui) 和 [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) 提供内置 Sui 的 Shizuku API 后端（分别为 GPL-3.0 与 MIT，见 [sui.txt](manager/app/src/main/assets/licenses/sui.txt) 与 [shizuku-api.txt](manager/app/src/main/assets/licenses/shizuku-api.txt)）；[RikkaApps/Sui](https://github.com/RikkaApps/Sui) 为 Shizuku 生态的参考。
- [NyaZygisk](https://github.com/HSSkyBoy/NyaZygisk) 提供内置 Zygisk 实现，许可证为 GPL-3.0，见 [nyazygisk.txt](manager/app/src/main/assets/licenses/nyazygisk.txt)。其内置的 LSPlt、Dobby、riscv64-inline-hook、bhook 与 YukiPLT 依赖保留各自许可。
- [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) 提供内置 Zygisk 运行状态检测，以及 Material 3 Expressive、Miuix 首页布局、壁纸调色和模块 Banner 参考。
- [LoliAPI](https://www.loliapi.com/docs/acg/) 提供在线壁纸图片。
- [MMRL](https://github.com/MMRLApp/MMRL) 的标签组件是模块下载体积标签的强调色参考，[仓库格式](https://github.com/MMRLApp/MMRL/blob/master/docs/REPO-JSON.md)也是模块生态的参考。TingSu 的在线模块仓库目前使用 KernelSU 的 Registry API。
- [7kimisu](https://github.com/hartgerinktarcila-design/7kimisu) 提供多 KMI 构建和打包参考。
- [COUI](https://github.com/suqi8/coui) 和 [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) 提供 Compose 组件。
- [Kernel-Assisted Superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/) 是 KernelSU 的灵感来源。
- [Magisk](https://github.com/topjohnwu/Magisk) 提供 Root 工具箱参考。
- [genuine](https://github.com/brevent/genuine/) 提供 APK v2 签名验证参考。
- [Diamorphine](https://github.com/m0nad/Diamorphine) 是 KernelSU 原项目的致谢之一。

`kernel/` 和 `uapi/` 使用 GPL-2.0-only，`uapi/` 头文件带 Linux-syscall-note，其余部分使用 GPL-3.0-or-later。参见 [LICENSE](LICENSE) 和 [安全反馈](SECURITY.md)。
