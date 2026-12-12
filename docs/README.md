**English** | [Español](README_ES.md) | [简体中文](README_CN.md) | [繁體中文](README_TW.md) | [日本語](README_JP.md) | [한국어](README_KR.md) | [Polski](README_PL.md) | [Português (Brasil)](README_PT-BR.md) | [Türkçe](README_TR.md) | [Русский](README_RU.md) | [Tiếng Việt](README_VI.md) | [Indonesia](README_ID.md) | [עברית](README_IW.md) | [हिंदी](README_IN.md) | [Italiano](README_IT.md)

# TingSu

<img src="https://kernelsu.org/logo.png" style="width: 96px;" alt="logo">

TingSu is based on KernelSU, a kernel-based root solution for Android devices. The links below refer to the upstream KernelSU project.

[![Latest release](https://img.shields.io/github/v/release/tiann/KernelSU?label=Release&logo=github)](https://github.com/tiann/KernelSU/releases/latest)
[![Weblate](https://img.shields.io/badge/Localization-Weblate-teal?logo=weblate)](https://hosted.weblate.org/engage/kernelsu)
[![Channel](https://img.shields.io/badge/Follow-Telegram-blue.svg?logo=telegram)](https://t.me/KernelSU)
[![License: GPL v2](https://img.shields.io/badge/License-GPL%20v2-orange.svg?logo=gnu)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)
[![GitHub License](https://img.shields.io/github/license/tiann/KernelSU?logo=gnu)](/LICENSE)

## Upstream updates

TingSu follows `tiann/KernelSU` on `main`. If the `upstream` remote is not already configured, add it with `git remote add upstream https://github.com/tiann/KernelSU.git`. Run `git fetch upstream` and then `git log --oneline HEAD..upstream/main` to review incoming commits. Keep TingSu changes on a separate branch before rebasing that branch onto `upstream/main`.

If you cloned with `--depth`, run `git fetch --unshallow --tags origin` before building a release. The build derives its version from Git history and tags.

The manager links to upstream release notes. To update an installed TingSu manager, use a newer APK with the same `ft.ting` application ID and signing key. An upstream KernelSU APK cannot update TingSu in place.

## Building and publishing TingSu

For a test APK without a GitHub Release, first fetch tags, then push the `test/v...` tag printed by `python scripts/tingsu_version.py --test-tag`. Download the verified APK from the run's `manager` artifact, not the intermediate Gradle artifact. A public prerelease still uses **Publish TingSu** with `test` on `main` or `dev`; use `stable` on `main` for a stable release.

Test and release tags share a three-digit counter, starting at `v0.0.1-001-<short Git SHA>`. Keep the tags, and only change `kernel/TINGSU_VERSION` when starting another series. Pushing the exact tag printed by `python scripts/tingsu_version.py` triggers a stable release. Configure `KEYSTORE` (Base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` to sign both test and stable APKs with the same certificate.

On Windows, use a full clone, Python 3, JDK 21 or newer, Android SDK 37.2, Build Tools 37.0.0, NDK r30, CMake and Rust with `aarch64-linux-android`. Run `pwsh -NoProfile -File scripts/build-preview.ps1 -Test` to build a debug-signed ARM64 APK in `dist/` without allocating a release number.

For an ARM64 APK with boot-patch support, export the Android debug signing certificate as DER and run `bash scripts/build-lkm.sh <cert.der> <artifact-directory>` on a Linux Docker host. This builds all eight KMIs for ARM64 and x86_64 using the same DDK build as CI. Install Android NDK r29 (`29.0.14206865`) alongside r30 on Windows and run `pwsh -NoProfile -File scripts/build-preview.ps1 -LkmArtifacts <artifact-directory> -Test`. The script validates all ARM64 modules against the APK certificate and builds the static `ksuinit` before packaging.

## Features

1. Kernel-based `su` and root access management.
2. Module system based on [metamodules](https://kernelsu.org/guide/metamodule.html): Pluggable infrastructure for systemless modifications.
3. [App Profile](https://kernelsu.org/guide/app-profile.html): Lock up the root power in a cage.

## Compatibility state

KernelSU officially supports Android GKI 2.0 devices (kernel 5.10+). Older kernels (4.14+) are also supported, but the kernel will need to be built manually.

With this, WSA, ChromeOS, and container-based Android are all supported.

Currently, the `arm64-v8a` and `x86_64` architectures are supported.

> [!CAUTION]
> Recent kernel versions have implemented a breaking change causing KernelSU to fail and potentially trigger a kernel panic on `x86_64`! Check the website for more info!

## Usage

- [Installation](https://kernelsu.org/guide/installation.html)
- [How to build](https://kernelsu.org/guide/how-to-build.html)
- [Official website](https://kernelsu.org/)

## Translation

To help translate KernelSU, we no longer accept translation contributions via Weblate. All translations are now handled using LLMs.

If you would like to add support for a new language, feel free to open a PR. Please note that modifications to existing English and Chinese translations are not accepted.

## Discussion

- Telegram: [@KernelSU](https://t.me/KernelSU)

## Security

For information on reporting security vulnerabilities in KernelSU, see [SECURITY.md](/SECURITY.md).

## License

- Files under the `kernel` and `uapi` directories are [GPL-2.0-only](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html). The `uapi` headers additionally carry the [Linux-syscall-note](https://spdx.org/licenses/Linux-syscall-note.html), so userspace programs may include them.
- All other parts except the `kernel` and `uapi` directories are [GPL-3.0-or-later](https://www.gnu.org/licenses/gpl-3.0.html).

## Credits

- [Kernel-Assisted Superuser](https://git.zx2c4.com/kernel-assisted-superuser/about/): The KernelSU idea.
- [Magisk](https://github.com/topjohnwu/Magisk): The powerful root tool.
- [genuine](https://github.com/brevent/genuine/): APK v2 signature validation.
- [Diamorphine](https://github.com/m0nad/Diamorphine): Some rootkit skills.
