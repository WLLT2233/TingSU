# TingSu

<img src="../manager/app/src/main/res/drawable-nodpi/ic_launcher_foreground.jpg" width="106" alt="TingSu cat app icon">

[简体中文](../README.md) · [Latest stable release](https://github.com/WLLT2233/TingSU/releases/latest) · [All releases](https://github.com/WLLT2233/TingSU/releases)

TingSu is an Android root manager based on [KernelSU](https://github.com/tiann/KernelSU). Its package name is `ft.ting`. The home screen shows the TingSu version and its upstream KernelSU base.

## Manager

- Manage superuser access, app profiles, modules, and metamodules.
- Choose Miuix, COUI, or Material. Miuix is the default. In landscape, move navigation between the side, top, and bottom. Wider windows show appearance controls alongside the live preview and modules in two columns.
- Set separate portrait and landscape wallpapers with crop, blur, brightness, contrast, and saturation. Customize the home layout, cards, stickers, title image, labels, and app font.
- Open Settings → Theme → Theme library to save, preview, and switch between themes, or import, export, and share `.tingsutheme` packs. Packs contain supported appearance options and artwork, not root grants, modules, or font files.
- Module authors can set a local card background in `module.prop`, for example `banner=assets/cover.webp`. PNG, JPEG, and WebP images must be inside the module; missing or invalid images fall back to the plain card.
- Portrait and landscape wallpaper settings each have an online gallery. Preview a random image, load another, or apply it to the selected orientation.
- Switch to TingBridge from the home screen to start the service with granted Root, wireless debugging, or USB ADB from a computer. Give apps one-time or persistent access. Root and ADB keep separate grants, and the service continues running when you switch back to SU.
- Switch to Built-in from the home screen to enable the built-in NyaZygisk engine and the built-in Sui extension. NyaZygisk injects Zygote without a separate Zygisk module; Sui provides a Shizuku API backend compatible with `Sui.init()` once Zygisk is available. Both are off by default, and enabling Sui takes effect after a reboot.
- Third-party apps can connect through TingBridge's Shizuku Provider, while clients that only call `Sui.init()` can use the built-in Sui backend. Clients that rely on the official Shizuku package name still require the corresponding official service.

## Downloads and compatibility

Download the signed APK from the [stable release](https://github.com/WLLT2233/TingSU/releases/latest). In-place updates require the same package name and signing certificate. See the [KernelSU installation guide](https://kernelsu.org/guide/installation.html).

The stable APK embeds 18 LKMs for ARM64 and x86_64 across nine KMIs. Match the KMI to the device kernel.

| Android kernel branch | LKM |
| --- | --- |
| Android 12 | `android12-5.10` |
| Android 13 | `android13-5.10`, `android13-5.15` |
| Android 14 | `android14-5.15`, `android14-6.1` |
| Android 15 | `android15-6.6` |
| Android 16 | `android16-6.12` |
| Android 17 | `android17-6.18-kg5`, `android17-6.18-kg6` |

Releases also include standalone LKMs, `ksud` for eight targets, `ksuinit` for ARM64, x86_64, and RISC-V, R8 mappings, and `SHA256SUMS`. RISC-V has userspace components in this matrix. The embedded `ksud` payloads include built-in NyaZygisk for ARM64, x86_64, and RISC-V, and built-in Sui for ARM64 and x86_64; Sui has no RISC-V payload.

## Local builds

For a Windows ARM64 preview, use a full Git clone, PowerShell 7, Python 3, JDK 21, Android SDK platform 37.2, Build Tools 37.0.0, NDK `30.0.16248370`, CMake 3.22.1, and Rust with the `aarch64-linux-android` target. Run from the repository root.

```powershell
pwsh -NoProfile -File scripts/build-preview.ps1 -Test
```

The script compiles and embeds ARM64 `ksud` and writes the debug APK and checksum to `dist/`. To include LKMs in a local debug build, run the [LKM build script](../scripts/build-lkm.sh) in Linux Docker with the same debug signing certificate, then rerun the preview script with `-LkmArtifacts <artifact directory>`. This also requires NDK `29.0.14206865` to build `ksuinit`. The built-in NyaZygisk and Sui payloads come from `external/NyaZygisk` and `userspace/sui`; stage each project's `zipRelease` output with `scripts/package_nyazygisk.py` or `userspace/sui/package.py` under `userspace/ksud/bin/<arch>/` before running the preview script. The Android workflows do this automatically.

## Upstream and releases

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
- For a stable build, fetch tags, generate and push the tag from `python scripts/tingsu_version.py`, or run **Publish TingSu** on `main` with `stable` selected. Commit bilingual notes under `docs/releases/` for every public release, using the version and serial as the filename, for example `v0.0.3-016.md`.
- Actions signs with `KEYSTORE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. The workflow publishes after verifying the embedded and uploaded artifacts.

## Credits and licenses

- [KernelSU](https://github.com/tiann/KernelSU) provides the upstream kernel, userspace, and Manager.
- [FinaSU](https://github.com/LyraVoid/FinaSU) informs the home layouts, title image, custom font, and local build flow.
- [Shizuku](https://github.com/RikkaApps/Shizuku) and [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) provide the TingBridge server and client protocol. [Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) provides wireless ADB pairing and transport code. Derived server and ADB code uses the [Apache 2.0 license](../manager/app/src/main/assets/licenses/shizuku.txt).
- [Sui](https://github.com/XiaoTong6666/Sui) and [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) provide the built-in Sui Shizuku API backend (GPL-3.0 and MIT respectively; see [sui.txt](../manager/app/src/main/assets/licenses/sui.txt) and [shizuku-api.txt](../manager/app/src/main/assets/licenses/shizuku-api.txt)). [RikkaApps/Sui](https://github.com/RikkaApps/Sui) is a Shizuku ecosystem reference.
- [NyaZygisk](https://github.com/HSSkyBoy/NyaZygisk) provides the built-in Zygisk engine under GPL-3.0; see [nyazygisk.txt](../manager/app/src/main/assets/licenses/nyazygisk.txt). Its bundled LSPlt, Dobby, riscv64-inline-hook, bhook, and YukiPLT dependencies retain their own licenses.
- [SukiSU-Nova](https://github.com/SukiSU-Nova/SukiSU-Nova) informs wallpaper cropping, theme transitions, and image color adjustment.
- [LoliAPI](https://www.loliapi.com/docs/acg/) supplies the online wallpaper gallery.
- [MMRL](https://github.com/MMRLApp/MMRL) informs the accent color of the module download-size label. Its [repository format](https://github.com/MMRLApp/MMRL/blob/master/docs/REPO-JSON.md) is a module ecosystem reference. TingSu currently uses the KernelSU Registry API for its online module catalog.
- [7kimisu](https://github.com/hartgerinktarcila-design/7kimisu) provides a reference for multi-KMI builds and packaging.
- [COUI](https://github.com/suqi8/coui) and [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) provide Compose components.
- [Kernel-Assisted Superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/) inspired KernelSU.
- [Magisk](https://github.com/topjohnwu/Magisk) provides a root toolkit reference.
- [genuine](https://github.com/brevent/genuine/) provides an APK v2 signature verification reference.
- [Diamorphine](https://github.com/m0nad/Diamorphine) is credited by the original KernelSU project.

`kernel/` and `uapi/` use GPL-2.0-only, with the Linux-syscall-note for `uapi/` headers. Other components use GPL-3.0-or-later. See [LICENSE](../LICENSE) and [security reporting](../SECURITY.md).
