"""Map an NyaZygisk release zip into ksud's embedded `nyazygisk/` payload layout.

The built-in engine is staged by ksud under `/data/adb/ksu/zygisk` with the same
layout the standalone NyaZygisk module installs: 64-bit binaries in `bin/` and
libraries in `lib64/`, plus the 32-bit pair in `lib/` when the ABI ships one.
"""

import argparse
import shutil
import struct
import tempfile
import zipfile
from pathlib import Path

# bindir -> (primary ABI, secondary ABI or None)
TARGETS = {
    "aarch64": ("arm64-v8a", "armeabi-v7a"),
    "x86_64": ("x86_64", "x86"),
    "riscv64": ("riscv64", None),
}

# ABI -> (ELF class, ELF machine)
ABI_ELF = {
    "arm64-v8a": (2, 183),
    "armeabi-v7a": (1, 40),
    "x86_64": (2, 62),
    "x86": (1, 3),
    "riscv64": (2, 243),
}


def validate_elf(data: bytes, abi: str, name: str) -> None:
    elf_class, machine = ABI_ELF[abi]
    if (
        len(data) < 64
        or data[:4] != b"\x7fELF"
        or data[4] != elf_class
        or data[5] != 1
        or struct.unpack_from("<H", data, 16)[0] not in (2, 3)
        or struct.unpack_from("<H", data, 18)[0] != machine
    ):
        raise ValueError(f"Invalid Android ELF for {abi}: {name}")


def package(zip_path: Path, assets: Path, target: str, force: bool = False) -> Path:
    primary, secondary = TARGETS[target]
    destination = assets / target / "nyazygisk"
    if (destination.exists() or destination.is_symlink()) and not force:
        raise FileExistsError(f"Refusing to overwrite existing package: {destination}")

    files: list[tuple[Path, bytes, int]] = []
    with zipfile.ZipFile(zip_path) as archive:
        names = set(archive.namelist())

        def read(name: str) -> bytes:
            if name not in names:
                raise ValueError(f"Missing {name} in {zip_path.name}")
            return archive.read(name)

        def add(abi: str, source_dir: str, source_name: str, dest: str, mode: int) -> None:
            full = f"{source_dir}/{abi}/{source_name}"
            data = read(full)
            validate_elf(data, abi, full)
            files.append((Path(dest), data, mode))

        # 64-bit pair
        add(primary, "bin", "zygiskd", "bin/zygiskd64", 0o755)
        add(primary, "lib", "libzygisk_ptrace.so", "bin/zygisk-ptrace64", 0o755)
        add(primary, "lib", "libzygisk.so", "lib64/libzygisk.so", 0o644)
        add(primary, "lib", "libsys_bridge.so", "lib64/libsys_bridge.so", 0o644)

        # 32-bit pair, for devices that still spawn a 32-bit zygote
        if secondary:
            add(secondary, "bin", "zygiskd", "bin/zygiskd32", 0o755)
            add(secondary, "lib", "libzygisk_ptrace.so", "bin/zygisk-ptrace32", 0o755)
            add(secondary, "lib", "libzygisk.so", "lib/libzygisk.so", 0o644)
            add(secondary, "lib", "libsys_bridge.so", "lib/libsys_bridge.so", 0o644)

        for shared, mode in (("module.prop", 0o644), ("sepolicy.rule", 0o644)):
            files.append((Path(shared), read(shared), mode))

    if destination.exists() or destination.is_symlink():
        stale = destination.with_name(f".nyazygisk-stale-{destination.parent.name}")
        if stale.exists():
            shutil.rmtree(stale)
        destination.rename(stale)
    else:
        stale = None

    destination.mkdir(parents=True)
    for relative, data, mode in files:
        output = destination / relative
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_bytes(data)
        output.chmod(mode)

    if stale is not None:
        shutil.rmtree(stale)
    return destination


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--zip", type=Path, required=True)
    parser.add_argument("--assets", type=Path, required=True)
    parser.add_argument("--target", choices=TARGETS, action="append", required=True)
    parser.add_argument("--force", action="store_true")
    parser.add_argument("--stage", type=Path, help="also write a staging copy under this directory (CI)")
    args = parser.parse_args()

    for target in args.target:
        with tempfile.TemporaryDirectory() as temporary:
            assets = args.stage if args.stage else args.assets
            print(package(args.zip, assets, target, args.force))
