# TingSu

<img align="right" src="../manager/app/src/main/res/drawable-nodpi/ic_launcher_foreground.jpg" width="128" alt="TingSu cat app icon">

[简体中文](../README.md) · **English**

TingSu is an Android root solution based on [KernelSU](https://github.com/tiann/KernelSU), with a kernel component, userspace tools, and a customizable Manager. The Manager uses package name `ft.ting` and shows both its TingSu version and its KernelSU base on the home screen.

[![Latest stable release](https://img.shields.io/github/v/release/WLLT2233/TingSU?label=Release&logo=github)](https://github.com/WLLT2233/TingSU/releases/latest)
[![Release workflow](https://github.com/WLLT2233/TingSU/actions/workflows/release.yml/badge.svg)](https://github.com/WLLT2233/TingSU/actions/workflows/release.yml)
[![License](https://img.shields.io/badge/License-GPLv2%20%2F%20GPLv3-orange?logo=gnu)](../LICENSE)

[Download Manager](https://github.com/WLLT2233/TingSU/releases/latest) · [All releases](https://github.com/WLLT2233/TingSU/releases) · [Security reporting](../SECURITY.md)

> Maintenance moves to `v1.0.0` and later; `v0.x` is no longer supported. If you use an older version, download the new APK from the release page once. The same package name and official signature allow an in-place upgrade.

## Features

1. **Root and module management:** Manage superuser access, app profiles, modules, and metamodules. Review module ZIPs in a queue before batch installation.
2. **Three Manager interfaces:** Choose Miuix, COUI, or Material, with landscape navigation, a two-column module list on wide screens, and a live appearance preview.
3. **Appearance and theme library:** Choose from six home presets or a freeform layout. Select Custom under Settings → Appearance → Home, then choose Edit layout. Drag the body of a widget to move it, or drag any corner to resize it. There is no grid snapping or persistent editor frame. Portrait and landscape are saved separately. Customize wallpaper, fonts, and `.tingsutheme` packs.
4. **Built-in extensions:** Enable NyaZygisk and Sui as needed, or use TingBridge to provide a Shizuku API to compatible apps.
5. **Dual-pane file browser:** Files is a permanent tab and does not require root. Browse two directories independently or enter a path directly. Shared storage is the default; opt into Root or Shizuku where available. Preview TXT, SH, and ZIP entries, view properties, change permissions, or explicitly confirm script execution and APK installation.

## Compatibility

- The Manager requires Android 12 or later. Installing the Manager does not guarantee kernel support for root. LKMs must match the device's kernel KMI and CPU architecture.
- The stable APK embeds 18 LKMs for ARM64 and x86_64 across the nine KMIs below. Standalone LKMs are also available on the release page.

| Android kernel branch | KMI |
| --- | --- |
| Android 12 | `android12-5.10` |
| Android 13 | `android13-5.10`, `android13-5.15` |
| Android 14 | `android14-5.15`, `android14-6.1` |
| Android 15 | `android15-6.6` |
| Android 16 | `android16-6.12` |
| Android 17 | `android17-6.18-kg5`, `android17-6.18-kg6` |

| Android asset | ARM64 | x86_64 | RISC-V |
| --- | --- | --- | --- |
| Embedded and standalone LKMs | ✓ | ✓ | — |
| `ksud` and `ksuinit` | ✓ | ✓ | ✓ |
| Built-in NyaZygisk | ✓ | ✓ | ✓ |
| Built-in Sui | ✓ | ✓ | — |

Standalone `ksud` builds also cover Linux musl and macOS on ARM64 and x86_64, and Windows on x86_64. The release page includes R8 mappings and the SHA-256 checksum manifest.

## Download, installation, and updates

1. Download the signed `TingSu_…-release.apk` from the [stable release page](https://github.com/WLLT2233/TingSU/releases/latest). Use `SHA256SUMS` to verify it. In-place upgrades require the same package name and signing certificate.
2. For a first-time root install, choose the kernel installation method that fits your device. See the [KernelSU installation guide](https://kernelsu.org/guide/installation.html). After installing and rebooting, confirm the status on the Manager home screen.
3. Tap the Manager's update notice to read the changelog, then choose Download APK. The app shows progress and verifies the file. When it is ready, choose Install update and confirm in the Android installer. You can still download the APK from the GitHub release page. Downloads and installs never start automatically.

### TingBridge, NyaZygisk, and Sui

- **TingBridge** has its own Shizuku dashboard, accessed from the icon at the top of Home. The device owner can start it with granted root access, wireless debugging, or USB ADB. Compatible apps can request one-time or persistent access. Root and ADB keep separate grants, and switching back to SU leaves the service running.
- **Built-in NyaZygisk** is off by default. In Settings, open **Built-in extensions** in the **Kernel extensions** group. Then enable it and reboot to check the injection status. The display distinguishes configuration, an external provider, the monitor process, and confirmed injection.
- **Built-in Sui** is off by default and requires a working Zygisk provider. Enable it and reboot, then check the bridge status on the same page. Apps that call `Sui.init()` can use the built-in backend; apps that rely on the official Shizuku package name still require that service.

For ordinary browsing, grant All files access once in Android Settings. This grants access to shared storage, not root access. Access to protected paths depends on the actual Root or Shizuku identity and its permissions.

## Troubleshooting

- **The Manager opens but reports that root is not installed.** Check whether the matching kernel or LKM is installed and running, and verify the KMI and architecture. Installing the APK does not grant root.
- **An in-place update fails.** Compare the package name and signing certificate of the installed app and the downloaded APK. Debug builds, other forks, or differently signed APKs cannot directly replace it.
- **An older Manager does not offer the `v1.0.0` update.** Older builds do not recognize the new release tag. Download and install the new APK once from the [stable release page](https://github.com/WLLT2233/TingSU/releases/latest).

## Local builds

For a Windows ARM64 preview, use a full Git clone, PowerShell 7, Python 3, JDK 21, Android SDK platform 37.2, Build Tools 37.0.0, NDK `30.0.16248370`, CMake 3.22.1, and Rust with the `aarch64-linux-android` target. Run from the repository root.

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -Test
```

The script builds and embeds ARM64 `ksud` and writes the debug APK and checksum to `dist/`. To embed LKMs, run the [LKM build script](../scripts/build-lkm.sh) in Linux Docker with the same debug signing certificate, then rerun the preview with `-LkmArtifacts <artifact directory>`. Building `ksuinit` also requires NDK `29.0.14206865`.

To test the built-in extensions, build `zipRelease` in the [NyaZygisk](../external/NyaZygisk/UPSTREAM.md) and [Sui](../userspace/sui/UPSTREAM.md) projects. Use the [NyaZygisk packager](../scripts/package_nyazygisk.py) and [Sui packager](../userspace/sui/package.py) to stage the payloads under `userspace/ksud/bin/<arch>/`. GitHub Actions prepares the payloads for official Android builds.

## Upstream and releases

Each GitHub Actions build fetches the latest upstream `main` for Sui and NyaZygisk and follows the recorded submodule commits. A three-way merge preserves TingSU's changes. If a component encounters a merge conflict, the build falls back to its vendored source. The Actions summary and release notes identify the fallback component, revisions, and conflict paths. Each `*-source-update.zip` records the exact sources and includes a `vendor.patch` that applies to the TingSU release commit. A vendored build has an empty patch.

Develop and publish stable builds from `main`. Add the upstream remote once, then review and integrate its changes.

```bash
git switch main
git remote add upstream https://github.com/tiann/KernelSU.git
git fetch upstream
git log --oneline main..upstream/main
git merge upstream/main
```

Update the [upstream version record](../kernel/KERNELSU_BASE_VERSION) after merging. Run `git describe --tags --always` on the integrated upstream commit to obtain the version name. The number in parentheses is 30000 plus the upstream commit count.

- Versions use `v1.0.0-21-<default Git abbreviation>`. The APK version name, filename, release tag, and kernel modules share that version. The serial continues from older releases without zero-padding. Test and stable builds share the serial; stable releases advance the first three fields with decimal carry.
- For a Beta, run **Publish TingSu** on `main` or `dev` and select `test`. It retains the current stable version's first three fields and increments only the serial. Download the officially signed `TingSu_…-beta.apk` from its GitHub prerelease; this does not replace the latest stable release. Pushing a `test/` tag only builds Actions artifacts.
- Beta notes are bilingual and cover only changes since the previous public release, without repeating earlier entries. Private builds, failed runs, and tag-only builds are not changelog baselines. The next stable release consolidates all changes since the previous public stable release.
- The Manager shows Release updates by default. Choose Beta under Settings → App update channel to show only Beta updates, then return to Home to check again. Downloads are manual and changing channels never offers an older build.
- For a stable build, fetch tags, generate and push the tag from `python scripts/tingsu_version.py`, or run **Publish TingSu** on `main` with `stable` selected. Before publishing, commit bilingual notes in [docs/releases](releases) using the version and serial as the filename, for example `v1.0.0-21.md`. Cover all cumulative changes since the previous public stable release, including features, fixes, compatibility, and build changes.
- Actions signs with `KEYSTORE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. The workflow publishes after verifying the embedded and uploaded artifacts.

## Credits and licenses

- [KernelSU](https://github.com/tiann/KernelSU) provides the upstream kernel, userspace, and Manager.
- [FinaSU](https://github.com/LyraVoid/FinaSU) informs the home layouts, title image, custom font, and local build flow.
- [Shizuku](https://github.com/RikkaApps/Shizuku) and [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) provide the TingBridge server and client protocol. [Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) provides wireless ADB pairing and transport code. Derived server and ADB code uses the [Apache 2.0 license](../manager/app/src/main/assets/licenses/shizuku.txt).
- [Sui](https://github.com/XiaoTong6666/Sui) and [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) provide the built-in Sui Shizuku API backend (GPL-3.0 and MIT respectively; see [sui.txt](../manager/app/src/main/assets/licenses/sui.txt) and [shizuku-api.txt](../manager/app/src/main/assets/licenses/shizuku-api.txt)). [RikkaApps/Sui](https://github.com/RikkaApps/Sui) is a Shizuku ecosystem reference.
- [NyaZygisk](https://github.com/HSSkyBoy/NyaZygisk) provides the built-in Zygisk engine under GPL-3.0; see [nyazygisk.txt](../manager/app/src/main/assets/licenses/nyazygisk.txt). Its bundled LSPlt, Dobby, riscv64-inline-hook, bhook, and YukiPLT dependencies retain their own licenses.
- [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) informs wallpaper cropping, theme transitions, image color adjustment, and module banners.
- [LoliAPI](https://www.loliapi.com/docs/acg/) supplies the online wallpaper gallery.
- [MMRL](https://github.com/MMRLApp/MMRL) informs the accent color of the module download-size label. Its [repository format](https://github.com/MMRLApp/MMRL/blob/master/docs/REPO-JSON.md) is a module ecosystem reference. TingSu currently uses the KernelSU Registry API for its online module catalog.
- [7kimisu](https://github.com/hartgerinktarcila-design/7kimisu) provides a reference for multi-KMI builds and packaging.
- [COUI](https://github.com/suqi8/coui) and [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) provide Compose components.
- [Kernel-Assisted Superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/) inspired KernelSU.
- [Magisk](https://github.com/topjohnwu/Magisk) provides a root toolkit reference.
- [genuine](https://github.com/brevent/genuine/) provides an APK v2 signature verification reference.
- [Diamorphine](https://github.com/m0nad/Diamorphine) is credited by the original KernelSU project.

`kernel/` and `uapi/` use GPL-2.0-only, with the Linux-syscall-note for `uapi/` headers. Other components use GPL-3.0-or-later. See [LICENSE](../LICENSE) and [security reporting](../SECURITY.md).
