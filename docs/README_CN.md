[English](README.md) | [Español](README_ES.md) | **简体中文** | [繁體中文](README_TW.md) | [日本語](README_JP.md) | [한국어](README_KR.md) | [Polski](README_PL.md) | [Português (Brasil)](README_PT-BR.md) | [Türkçe](README_TR.md) | [Русский](README_RU.md) | [Tiếng Việt](README_VI.md) | [Indonesia](README_ID.md) | [עברית](README_IW.md) | [हिंदी](README_IN.md) | [Italiano](README_IT.md)

# TingSu

<img src="https://kernelsu.org/logo.png" style="width: 96px;" alt="logo">

TingSu 基于 KernelSU，一个 Android 上基于内核的 Root 方案。下方链接指向上游 KernelSU 项目。

[![Latest release](https://img.shields.io/github/v/release/tiann/KernelSU?label=Release&logo=github)](https://github.com/tiann/KernelSU/releases/latest)
[![Weblate](https://img.shields.io/badge/Localization-Weblate-teal?logo=weblate)](https://hosted.weblate.org/engage/kernelsu)
[![Channel](https://img.shields.io/badge/Follow-Telegram-blue.svg?logo=telegram)](https://t.me/KernelSU)
[![License: GPL v2](https://img.shields.io/badge/License-GPL%20v2-orange.svg?logo=gnu)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)
[![GitHub License](https://img.shields.io/github/license/tiann/KernelSU?logo=gnu)](/LICENSE)

## 同步上游更新

TingSu 跟踪 `tiann/KernelSU` 的 `main` 分支。如果还没有配置 `upstream`，可运行 `git remote add upstream https://github.com/tiann/KernelSU.git`。运行 `git fetch upstream` 获取上游，再通过 `git log --oneline HEAD..upstream/main` 查看新提交。将 TingSu 的修改保存在独立分支后，再把该分支变基到 `upstream/main`。

如果使用了浅克隆，发布构建前请运行 `git fetch --unshallow --tags origin`。构建版本依赖 Git 提交历史和标签。

同步上游代码后，更新 [`kernel/KERNELSU_BASE_VERSION`](../kernel/KERNELSU_BASE_VERSION) 为实际纳入的 KernelSU 版本。版本名取 `git describe --tags --always <上游提交>`，括号内的版本码等于 `30000` 加上 `git rev-list --count <上游提交>`。管理器会在「关于」页显示此版本。

管理器可以查看上游发布说明。要覆盖升级已安装的 TingSu 管理器，需要使用同一签名密钥签名、包名仍为 `ft.ting` 的更新版 APK。上游 KernelSU APK 不能直接覆盖升级 TingSu。

## TingSu 构建与发布

版本起点是 [`v0.0.1-001`](../kernel/TINGSU_VERSION)。完整名称为 `v0.0.1-001-<Git 短提交号>`，管理器和 LKM 使用相同的版本名。测试版和正式版共用序号，发布时根据同一大版本的已有标签自动加一，例如测试版 `001`、正式版 `002`、测试版 `003`。不需要逐次改文件。到 `999` 或切换大版本时，将 `kernel/TINGSU_VERSION` 改为新系列的起点，如 `v0.0.2-001`。括号内的版本码和 UAPI 数字仍按 KernelSU 的规则生成，同一次提交的两个发行版版本码相同。

- 测试版：执行 `git fetch origin --tags`，再为待测提交推送 `python scripts/tingsu_version.py --test-tag` 输出的 `test/v...` 标签。下载对应 Actions 任务的 `manager` 产物。它用正式签名和 `ft.ting` 包名，不会发布 GitHub Release；不要安装 `intermediate-manager-not-for-install` 中的中间包。若确实要公开预发布，才在 `main` 或 `dev` 手动运行 `Publish TingSu` 并选择 `test`。
- 正式版：在 `main` 选择 `stable`。也可先用 `git fetch origin --tags` 同步标签，再推送 `python scripts/tingsu_version.py` 输出的完整标签。不要删除或复用历史发行标签。
- 两种发行都使用 Actions 的 `KEYSTORE`（Base64）、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。LKM 校验对应的 APK 签名证书，测试版与正式版用同一密钥可覆盖更新。

Windows 本地构建 ARM64 预览：使用完整 Git 克隆、Python 3、JDK（CI 使用 21）、SDK 平台 37.2、Build Tools 37.0.0、NDK r30、CMake 3.22.1 和含 `aarch64-linux-android` 目标的 Rust 工具链。用官方 Android SDK Manager 安装平台并确认对应许可后，在仓库根目录运行：

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -Test
```

脚本本地编译 `ksud`、打包并校验 ARM64 调试 APK，输出到 `dist/`。预览复用当前提交上最新的本地发行标签，没有匹配标签时预览下一号。它不占用发行号。

要构建可测试安装补丁的 ARM64 APK，先用调试签名证书编译整套 LKM。在 Windows 上完成一次预览构建后，导出证书：

```powershell
keytool -exportcert -alias androiddebugkey -keystore "$env:USERPROFILE/.android/debug.keystore" -storepass android -file target/tingsu-debug-cert.der
```

在可访问同一源码和证书的 Linux Docker 环境中，从仓库根目录构建 ARM64 和 x86_64 的八组 LKM：

```bash
bash scripts/build-lkm.sh target/tingsu-debug-cert.der dist/lkm-artifacts
```

在 Windows SDK 中额外安装用于静态链接 `ksuinit` 的 NDK r29（`29.0.14206865`），再把上述产物传给本地打包脚本：

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -LkmArtifacts dist/lkm-artifacts -Test
```

脚本校验八个 ARM64 LKM 的架构、内核分支和签名指纹，构建并嵌入静态 `ksuinit`，输出 `*-arm64-v8a-lkm-debug.apk`。GitHub 发行包使用同一份 KMI 清单，覆盖 ARM64 和 x86_64。发行包还提供 RISC-V 用户空间组件，当前上游矩阵没有 RISC-V LKM。

后续可参考 FinaSU 的本地构建顺序和 7kimisu 的多 KMI 打包流程。兼容性和内核更新以 KernelSU 上游为准。[FinaSU](https://github.com/LyraVoid/FinaSU) · [7kimisu](https://github.com/hartgerinktarcila-design/7kimisu)

## 特性

- 基于内核的 `su` 和权限管理。
- 基于 [metamodules](https://kernelsu.org/zh_CN/guide/metamodule.html) 的模块系统：可插拔的模块架构。
- [App Profile](https://kernelsu.org/zh_CN/guide/app-profile.html): 把 Root 权限关进笼子里。

## 兼容状态

KernelSU 官方支持 GKI 2.0 的设备（内核版本5.10以上）；旧内核也是兼容的（最低4.14+），不过需要自己编译内核。

WSA, ChromeOS 和运行在容器上的 Android 也可以与 KernelSU 一起工作。

目前支持 `arm64-v8a` 和 `x86_64` 架构。

> [!CAUTION]
> 最近的内核版本引入了一项破坏性更改，导致 KernelSU 在 `x86_64` 上运行失败，甚至可能引发内核恐慌 (kernel panic)！请查看网站获取更多信息！

## 使用方法

- [安装教程](https://kernelsu.org/zh_CN/guide/installation.html)
- [如何构建？](https://kernelsu.org/zh_CN/guide/how-to-build.html)
- [官方网站](https://kernelsu.org/zh_CN/)

## 参与翻译

要将 KernelSU 翻译成您的语言，或完善现有的翻译，请使用 [Weblate](https://hosted.weblate.org/engage/kernelsu/)。现已不再接受有关管理器翻译的PR，因为这会与Weblate冲突。

## 讨论

- Telegram: [@KernelSU](https://t.me/KernelSU)

## 安全性

有关报告 KernelSU 安全漏洞的信息，请参阅 [SECURITY.md](/SECURITY.md)。

## 许可证

- 目录 `kernel` 和 `uapi` 下所有文件为 [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)。
- 除 `kernel` 和 `uapi` 目录的其他部分均为 [GPL-3.0-or-later](https://www.gnu.org/licenses/gpl-3.0.html)。

## 鸣谢

- [kernel-assisted-superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/)：KernelSU 的灵感。
- [Magisk](https://github.com/topjohnwu/Magisk)：强大的 root 工具箱。
- [genuine](https://github.com/brevent/genuine/)：apk v2 签名验证。
- [Diamorphine](https://github.com/m0nad/Diamorphine)：一些 rootkit 技巧。
