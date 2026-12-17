"""Verify that the deliverable APK, not the intermediate Gradle APK, is flash-ready."""

import argparse
import hashlib
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

from prepare_ksud_assets import KMIS, MACHINES, validate_elf

ABIS = {"arm64-v8a": "aarch64", "x86_64": "x86_64", "riscv64": "riscv64"}


def output(*args):
    return subprocess.check_output(args, encoding="utf-8", errors="replace")


def verify(apk, args):
    badging = output(args.aapt, "dump", "badging", apk)
    if not badging.startswith(f"package: name='{args.package_name}' "):
        raise ValueError(f"{apk}: expected application ID {args.package_name}")
    if args.version_name and f" versionName='{args.version_name}' " not in f"{badging.splitlines()[0]} ":
        raise ValueError(f"{apk}: expected versionName {args.version_name}")
    signature = output(args.apksigner, "verify", "--print-certs", apk)
    certificates = set(re.findall(
        r"^(?:Signer #\d+|V[1-4] Signer:) certificate SHA-256 digest: ([0-9a-f]{64})\s*$",
        signature, re.M | re.I,
    ))
    if {digest.lower() for digest in certificates} != {args.cert_hash}:
        raise ValueError(f"{apk}: unexpected signing certificate")

    count = 0
    with ZipFile(apk) as archive:
        for abi, arch in ABIS.items():
            native = archive.read(f"lib/{abi}/libksud.so")
            if native[:7] != b"\x7fELF\x02\x01\x01" or int.from_bytes(native[18:20], "little") != MACHINES[arch]:
                raise ValueError(f"{apk}: invalid ksud for {abi}")
            assets = [(args.artifacts / f"ksuinit-{arch}" / "ksuinit", None)]
            if arch != "riscv64":
                assets += [
                    (args.artifacts / f"{arch}-{kmi}-lkm" / f"{kmi}_kernelsu.ko", kmi)
                    for kmi in KMIS
                ]
            for path, kmi in assets:
                validate_elf(path, arch, kmi, args.cert_hash, args.package_name)
                encoded = subprocess.run(
                    [args.encoder, path], stdout=subprocess.PIPE, check=True
                ).stdout
                if not encoded or path.name.encode() not in native or encoded not in native:
                    raise ValueError(f"{apk}: {abi}/libksud.so is missing embedded {path.name}")
                count += 1
    print(f"{apk}: verified {count} embedded assets, package, and signer")
    return hashlib.sha256(apk.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aapt", required=True)
    parser.add_argument("--apksigner", required=True)
    parser.add_argument("--cert-hash", required=True)
    parser.add_argument("--package-name", default="ft.ting")
    parser.add_argument("--version-name", default="")
    parser.add_argument("--artifacts", required=True, type=Path)
    parser.add_argument("--encoder", required=True)
    parser.add_argument("apk", nargs="+", type=Path)
    args = parser.parse_args()
    try:
        for apk in args.apk:
            digest = verify(apk, args)
            apk.with_suffix(".apk.sha256").write_text(f"{digest}  {apk.name}\n", encoding="ascii")
    except (OSError, ValueError, KeyError, subprocess.CalledProcessError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
