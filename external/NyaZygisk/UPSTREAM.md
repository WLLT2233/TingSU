# NyaZygisk upstream provenance

This directory is TingSU's vendored copy of NyaZygisk, the Zygote injection
engine ksud embeds as the built-in Zygisk implementation. Upstream source,
copyright headers and license texts are retained.

## Pinned sources

- NyaZygisk: https://github.com/HSSkyBoy/NyaZygisk commit
  `d09fb454adcfc6edec5925269862c54b3d15da22` (v2.7, work directory
  `/data/system_de/nyazygisk`).
- LSPlt: https://github.com/JingMatrix/LSPlt commit
  `a89012ef2d1dbc62b6fc205cb941f00a9c9a3d18`.
- Dobby: https://github.com/LSPosed/Dobby commit
  `c1da0315d7a2069bde2ab432e45d4ab6df91237a`.
- riscv64-inline-hook: https://github.com/eirv/riscv64-inline-hook commit
  `aabeea02d25a299eb942e4f2dbe5f885ac505cce`.
- bhook: https://github.com/HSSkyBoy/bhook commit
  `4e0559b13a150eb3c63e4d19ad39aadc2e708e80`.
- YukiPLT: https://github.com/Rouyashiki/YukiPLT commit
  `94dca61f3c8ae5ec69e663d427104e3647191371`.

## Retained license terms

NyaZygisk is GPL-3.0. The license text is preserved in `LICENSE` and shipped
in the manager under `assets/licenses/nyazygisk.txt`. The bundled dependency
sources retain their own license files.

## Local integration changes

- `loader/src/common/files.cpp` includes `<cstdlib>` so `malloc`/`free` are
  declared when compiling with NDK r30.
- TingSU packages the release build into `userspace/ksud/bin/<arch>/nyazygisk`
  with `scripts/package_nyazygisk.py`; ksud stages it under
  `/data/adb/ksu/zygisk` and drives its `stage` commands at the matching boot
  stages.
