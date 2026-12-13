import contextlib
import io
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

import prepare_ksud_assets as assets


def arm64_module_bytes(package_name: str, signature: str) -> bytes:
    header = bytearray(64)
    header[:7] = b"\x7fELF\x02\x01\x01"
    struct.pack_into("<HH", header, 16, 1, assets.MACHINES["aarch64"])
    return (
        bytes(header)
        + b"vermagic=5.10.100-android12-1 SMP\x00"
        + f"welcome to KernelSU version 32768, package name {package_name}\n\x00".encode()
        + signature.encode()
        + b"\x00"
    )


class AssetMatrixTests(unittest.TestCase):
    def test_partial_matrix_fails_without_staging_any_modules(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            bin_dir = root / "bin"
            (bin_dir / "aarch64").mkdir(parents=True)
            module = root / "aarch64-android12-5.10-lkm" / "android12-5.10_kernelsu.ko"
            module.parent.mkdir()
            signature = "a" * 64
            module.write_bytes(arm64_module_bytes("ft.ting", signature))
            assets.validate_elf(module, "aarch64", "android12-5.10", signature, "ft.ting")
            with self.assertRaisesRegex(ValueError, "expected x86_64"):
                assets.validate_elf(module, "x86_64", "android12-5.10", signature, "ft.ting")
            with self.assertRaisesRegex(ValueError, "certificate hash"):
                assets.validate_elf(module, "aarch64", "android12-5.10", "b" * 64, "ft.ting")

            errors = io.StringIO()
            with (
                patch.object(assets, "BIN_DIR", bin_dir),
                patch("sys.argv", [
                    "prepare_ksud_assets.py", "stage", "--lkm-artifacts", directory,
                    "--arch", "aarch64", "--cert-hash", signature,
                ]),
                contextlib.redirect_stderr(errors),
            ):
                self.assertEqual(assets.main(), 1)
            self.assertIn("android15-6.6_kernelsu.ko", errors.getvalue())
            self.assertIn("android17-6.18-kg5_kernelsu.ko", errors.getvalue())
            self.assertIn("android17-6.18-kg6_kernelsu.ko", errors.getvalue())
            self.assertEqual(list((bin_dir / "aarch64").iterdir()), [])

    def test_pr_module_requires_exact_manager_package_even_with_matching_certificate(self):
        with tempfile.TemporaryDirectory() as directory:
            module = Path(directory) / "android12-5.10_kernelsu.ko"
            signature = "a" * 64
            for package_name in ("", "ft.ting", "other.manager"):
                with self.subTest(package_name=package_name):
                    module.write_bytes(arm64_module_bytes(package_name, signature))
                    with self.assertRaisesRegex(ValueError, "expected manager package"):
                        assets.validate_elf(module, "aarch64", "android12-5.10", signature, "ft.ting.pr")
            module.write_bytes(arm64_module_bytes("ft.ting.pr", signature))
            assets.validate_elf(module, "aarch64", "android12-5.10", signature, "ft.ting.pr")

    def test_split_module_must_match_the_requested_generation(self):
        with tempfile.TemporaryDirectory() as directory:
            module = Path(directory) / "android17-6.18-kg6_kernelsu.ko"
            signature = "a" * 64
            module.write_bytes(arm64_module_bytes("ft.ting", signature).replace(
                b"5.10.100-android12-1", b"6.18.65-android17-6"
            ))
            assets.validate_elf(module, "aarch64", "android17-6.18-kg6", signature, "ft.ting")
            with self.assertRaisesRegex(ValueError, "expected KMI generation 5"):
                assets.validate_elf(module, "aarch64", "android17-6.18-kg5", signature, "ft.ting")

    def test_split_ddk_module_without_generation_uses_exact_patch(self):
        with tempfile.TemporaryDirectory() as directory:
            module = Path(directory) / "android17-6.18-kg6_kernelsu.ko"
            signature = "a" * 64
            for release, valid in (
                (b"6.18.65", True), (b"6.18.65-4k", True), (b"6.18.650", False),
                (b"6.18.32", False), (b"6.18.65-android17-5", False),
            ):
                with self.subTest(release=release):
                    module.write_bytes(arm64_module_bytes("ft.ting", signature).replace(
                        b"5.10.100-android12-1", release
                    ))
                    if valid:
                        assets.validate_elf(module, "aarch64", "android17-6.18-kg6", signature, "ft.ting")
                    else:
                        with self.assertRaisesRegex(ValueError, "expected KMI generation 6"):
                            assets.validate_elf(module, "aarch64", "android17-6.18-kg6", signature, "ft.ting")


if __name__ == "__main__":
    unittest.main()
