# TingSu

<img src="../manager/app/src/main/res/drawable-nodpi/ic_launcher_foreground.jpg" width="106" alt="TingSu cat app icon">

[简体中文](../README.md) · [Latest stable release](https://github.com/WLLT2233/TingSU/releases/latest) · [All releases](https://github.com/WLLT2233/TingSU/releases)

TingSu is an Android root solution based on [KernelSU](https://github.com/tiann/KernelSU), with a kernel component, userspace tools, and a customizable Manager. The Manager uses package name `ft.ting` and shows both its TingSu version and its KernelSU base on the home screen.

## Download and installation

1. Download the signed `TingSu_…-release.apk` from the [stable release page](https://github.com/WLLT2233/TingSU/releases/latest). In-place upgrades require the same package name and signing certificate. Use the release's `SHA256SUMS` to verify downloads.
2. Open the Manager to see the installation status and kernel details. For a first-time root install, choose the kernel installation method that fits your device. Match any LKM to the device's KMI and CPU architecture. See the [KernelSU installation guide](https://kernelsu.org/guide/installation.html).
3. After installing and rebooting, confirm the status on the Manager home screen, then enable any built-in extensions you need.

### Compatibility and release assets

The stable APK embeds 18 LKMs for ARM64 and x86_64 across nine KMIs. These LKMs are also available as standalone release assets.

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

## Manager features

- Manage superuser access, app profiles, modules, and metamodules.
- Choose Miuix, COUI, or Material. Miuix is the default. Move landscape navigation to the side, top, or bottom. Wider windows show appearance controls next to a live preview and modules in two columns.
- Customize the home layout, cards, stickers, title image, labels, and app font. Choose local or preview online wallpapers separately for portrait and landscape, with crop, blur, brightness, contrast, and saturation controls.
- Open Settings → Theme → Theme library to save, preview, and switch between themes, or import, export, and share `.tingsutheme` packs. Packs contain supported appearance options and images. Root grants, modules, and font files are managed separately.
- Module authors can set `banner=assets/cover.webp` in `module.prop` for a PNG, JPEG, or WebP card background inside the module directory. The plain card appears when its image is unavailable.
- Browse and manage authorized directories in File Workspace. Open or share module ZIPs to review them in a queue before installing one or several.

### TingBridge, NyaZygisk, and Sui

- **TingBridge** can be started by the device owner using granted root access, wireless debugging, or USB ADB from a computer. Compatible apps use its Shizuku Provider with one-time or persistent grants. Root and ADB keep separate grants, and the service continues running when you switch back to SU.
- **Built-in NyaZygisk** is off by default. Enable it on the Built-in page and reboot, then check the injection status. The Manager shows the status of a separate Zygisk provider when one is installed.
- **Built-in Sui** is off by default and requires a working Zygisk provider. Enable it and reboot to provide a Shizuku API backend to apps that call `Sui.init()`. Apps that rely on the official Shizuku package name still require that service.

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

- Versions use `v0.0.3-016-<12-character Git hash>`, starting at `v0.0.1-001`. Stable versions advance through the first three fields with decimal carry, for example `v0.0.9 → v0.1.0` and `v0.9.9 → v1.0.0`. Test and stable builds share the release serial.
- For a test build, fetch tags, generate a tag with `python scripts/tingsu_version.py --test-tag`, and push it. Download the `manager` artifact from the corresponding Actions run.
- For a stable build, fetch tags, generate and push the tag from `python scripts/tingsu_version.py`, or run **Publish TingSu** on `main` with `stable` selected. Before publishing, commit bilingual notes in [docs/releases](releases) using the version and serial as the filename, for example `v0.0.4-018.md`. Cover all cumulative changes since the previous public stable release, including features, fixes, compatibility, and build changes.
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
