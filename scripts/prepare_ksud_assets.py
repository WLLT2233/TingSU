"""Stage validated build artifacts in the layout used by rust-embed."""

import argparse
import json
from pathlib import Path
import re
import shutil
import struct
import sys


KMIS = (
    "android12-5.10",
    "android13-5.10",
    "android13-5.15",
    "android14-5.15",
    "android14-6.1",
    "android15-6.6",
    "android16-6.12",
    "android17-6.18-kg5",
    "android17-6.18-kg6",
)
MACHINES = {"aarch64": 183, "x86_64": 62, "riscv64": 243}
BIN_DIR = Path(__file__).resolve().parents[1] / "userspace" / "ksud" / "bin"
# DDK 20261202 module releases may omit the Android generation in vermagic.
# Check the exact kernel patch version from the pinned DDK in that case.
SPLIT_DDK_PATCHES = {"android17-6.18-kg5": b"6.18.32", "android17-6.18-kg6": b"6.18.65"}


def validate_elf(
    path: Path, arch: str, kmi: str | None, cert_hash: str, package_name: str
) -> None:
    data = path.read_bytes()
    if len(data) < 64 or data[:7] != b"\x7fELF\x02\x01\x01":
        raise ValueError(f"{path}: expected little-endian ELF64")
    elf_type, machine = struct.unpack_from("<HH", data, 16)
    if machine != MACHINES[arch]:
        raise ValueError(f"{path}: expected {arch} (ELF machine {MACHINES[arch]})")
    if kmi is not None:
        if elf_type != 1:
            raise ValueError(f"{path}: expected a relocatable kernel module")
        android, version, *generation = kmi.split("-")
        vermagic = re.search(rb"(?:^|\x00)vermagic=([^\x00]+)", data)
        if not vermagic or not vermagic[1].startswith(f"{version}.".encode()):
            raise ValueError(f"{path}: expected {version}.x in vermagic")
        android_release = re.search(rb"-(android\d+)(?:-|\+|\s|$)", vermagic[1])
        if android_release and android_release[1] != android.encode():
            raise ValueError(f"{path}: expected {android} in vermagic")
        if generation:
            expected = generation[0].removeprefix("kg")
            actual = re.search(rb"-android\d+-(\d+)(?:-|\+|\s|$)", vermagic[1])
            build_version = re.match(rb"\d+\.\d+\.\d+(?=-|\+|\s|$)", vermagic[1])
            if actual:
                correct_generation = actual[1] == expected.encode()
            else:
                correct_generation = build_version is not None and build_version[0] == SPLIT_DDK_PATCHES.get(kmi)
            if not correct_generation:
                raise ValueError(f"{path}: expected KMI generation {expected} in vermagic")
        manager = re.search(rb"welcome to KernelSU version [0-9]+, package name ([^\n\x00]*)\n\x00", data)
        if not manager or manager[1] != package_name.encode():
            found = repr(manager[1].decode(errors="replace")) if manager else "missing"
            raise ValueError(f"{path}: expected manager package {package_name!r}, found {found}")
        if cert_hash and cert_hash.encode() + b"\x00" not in data:
            raise ValueError(f"{path}: module does not contain the APK certificate hash")
        return

    offset = struct.unpack_from("<Q", data, 32)[0]
    entry_size, count = struct.unpack_from("<HH", data, 54)
    if elf_type not in (2, 3) or offset < 64 or entry_size != 56 or not count:
        raise ValueError(f"{path}: expected an executable with ELF program headers")
    if offset + entry_size * count > len(data):
        raise ValueError(f"{path}: truncated ELF program headers")
    segments = {
        struct.unpack_from("<I", data, offset + index * entry_size)[0]
        for index in range(count)
    }
    if 1 not in segments or segments.intersection((2, 3)):
        raise ValueError(f"{path}: ksuinit must be statically linked")


def stage_payloads(source: Path, payload: str, arch: str) -> None:
    source_dir = source / arch / payload
    target_dir = BIN_DIR / arch / payload
    if target_dir.exists():
        shutil.rmtree(target_dir)
    target_dir.parent.mkdir(parents=True, exist_ok=True)
    shutil.copytree(source_dir, target_dir)


def validate_payload(source: Path, payload: str, arch: str, problems: list[str]) -> bool:
    source_dir = source / arch / payload
    if not source_dir.is_dir():
        return False
    if payload == "nyazygisk":
        required = ("module.prop", "sepolicy.rule")
        if not (source_dir / "bin" / "zygiskd64").is_file() and not (
            source_dir / "bin" / "zygiskd32"
        ).is_file():
            problems.append(f"{source_dir}: missing staged NyaZygisk binaries")
        if not all((source_dir / name).is_file() for name in required):
            problems.append(f"{source_dir}: missing NyaZygisk metadata")
        return True
    if not (source_dir / "payload.json").is_file():
        problems.append(f"{source_dir}: missing Sui payload manifest")
    return True


def stage(args: argparse.Namespace) -> int:
    files = []
    problems = []
    for arch in args.arch or MACHINES:
        if args.lkm_artifacts is not None and arch != "riscv64":
            for kmi in KMIS:
                name = f"{kmi}_kernelsu.ko"
                path = args.lkm_artifacts / f"{arch}-{kmi}-lkm" / name
                files.append((path, arch, kmi))
            expected = {f"{kmi}_kernelsu.ko" for kmi in KMIS}
            for path in (BIN_DIR / arch).glob("*_kernelsu.ko"):
                if path.name not in expected:
                    problems.append(f"Unexpected staged module: {path}")
        if args.ksuinit_artifacts is not None:
            path = args.ksuinit_artifacts / f"ksuinit-{arch}" / "ksuinit"
            files.append((path, arch, None))

    for path, arch, kmi in files:
        try:
            validate_elf(path, arch, kmi, args.cert_hash, args.package_name)
        except (OSError, ValueError) as error:
            problems.append(str(error))
    payload_archs = []
    if args.builtin_zygisk_artifacts is not None:
        for arch in ("aarch64", "x86_64", "riscv64"):
            if validate_payload(args.builtin_zygisk_artifacts, "nyazygisk", arch, problems):
                payload_archs.append((args.builtin_zygisk_artifacts, "nyazygisk", arch))
            else:
                problems.append(f"{args.builtin_zygisk_artifacts / arch / 'nyazygisk'}: missing payload")
    if args.sui_artifacts is not None:
        for arch in ("aarch64", "x86_64"):
            if validate_payload(args.sui_artifacts, "sui", arch, problems):
                payload_archs.append((args.sui_artifacts, "sui", arch))
            else:
                problems.append(f"{args.sui_artifacts / arch / 'sui'}: missing payload")

    if problems:
        print("Cannot prepare ksud assets:\n" + "\n".join(problems), file=sys.stderr)
        return 1

    if not args.verify_only:
        for path, arch, _ in files:
            destination = BIN_DIR / arch / path.name
            if not destination.exists() or destination.read_bytes() != path.read_bytes():
                shutil.copyfile(path, destination)
        for source, payload, arch in payload_archs:
            stage_payloads(source, payload, arch)
    print(f"Verified {len(files)} ksud assets and {len(payload_archs)} embedded payloads.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("matrix", help="print the GitHub Actions KMI matrix")
    commands.add_parser("kmis", help="print one supported KMI per line")
    prepare = commands.add_parser("stage", help="validate and stage build artifacts")
    prepare.add_argument("--lkm-artifacts", type=Path)
    prepare.add_argument("--ksuinit-artifacts", type=Path)
    prepare.add_argument("--builtin-zygisk-artifacts", type=Path)
    prepare.add_argument("--sui-artifacts", type=Path)
    prepare.add_argument("--arch", choices=MACHINES, action="append")
    prepare.add_argument("--package-name", default="ft.ting")
    prepare.add_argument("--cert-hash", default="")
    prepare.add_argument("--verify-only", action="store_true")
    args = parser.parse_args()
    if args.command == "matrix":
        print(json.dumps({"kmi": KMIS}, separators=(",", ":")))
    elif args.command == "kmis":
        print("\n".join(KMIS))
    else:
        if (
            args.lkm_artifacts is None
            and args.ksuinit_artifacts is None
            and args.builtin_zygisk_artifacts is None
            and args.sui_artifacts is None
        ):
            parser.error(
                "specify at least one of --lkm-artifacts, --ksuinit-artifacts, "
                "--builtin-zygisk-artifacts or --sui-artifacts"
            )
        if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+", args.package_name):
            parser.error("--package-name must be a valid Android application ID")
        if args.cert_hash and not re.fullmatch("[0-9a-f]{64}", args.cert_hash):
            parser.error("--cert-hash must be a lowercase SHA-256 hash")
        return stage(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())
