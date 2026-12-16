# Sui upstream provenance

This directory is TingSU's vendored copy of Sui, the Shizuku API implementation
that runs as a Zygisk module. Upstream source, copyright headers and license
texts are retained.

The backend is Sui upstream; the frontend and the integration are maintained
by TingSU, originating from FinaSU's vendored integration.

## Pinned sources

- Sui: https://github.com/XiaoTong6666/Sui
  commit `d550a7b7e0e3fc72cd7e53652112c8cfeeb399f3` (v13.5.4.3).
- Shizuku-API (Sui's `api` submodule): https://github.com/XiaoTong6666/Shizuku-API
  commit `67ee5b8ac2bd128a2d7e48a1c5576d10e1a16fca` (api 13.1.5).

## Acknowledgements

Thanks to the Sui Contributors and RikkaW for Sui and Shizuku-API. Original
authors are the Sui Contributors and RikkaW (Shizuku-API). Individual source
headers carry the upstream notices; no copyright notice has been replaced with
TingSU attribution.

## Retained license terms

Sui is GPL-3.0; Shizuku-API is MIT. Both `LICENSE` files are preserved verbatim.
TingSU is GPL-3.0, so the combined work is redistributable. Copies are shipped
in the manager under `assets/licenses/sui.txt` and
`assets/licenses/shizuku-api.txt`.

## Local integration changes

- Manager identity is read only by the root server. Root-authenticated UID
  snapshots carry its package, UID and certificate to system_server; package UID
  and certificate are checked again before management access is granted.
- The native bridge prefilter defers the registered UID to Java verification.
  Other hidden callers retain the existing filtering rules. Shell servers never
  publish identity or permission snapshots.
- The root server refreshes the identity snapshot and removes obsolete manager
  root grants after a UID change. Failed bridge updates keep the one-second retry.
- `SuiDiagnostics` reads the permission database without recovery or writes and
  queries a root-only bridge action for actual routing membership and binder state.
- `SUI_FOREGROUND=1` and upstream's `--foreground` keep the starter attached
  to its supervisor for child reaping.
- The repository build driver accepts `SUI_BUILD_TYPE=debug` to retain Java and
  native diagnostics; release remains the default with log stripping unchanged.
