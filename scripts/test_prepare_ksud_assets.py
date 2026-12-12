import contextlib
import io
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch

import prepare_ksud_assets as assets


class AssetMatrixTests(unittest.TestCase):
    def test_partial_matrix_fails_without_staging_any_modules(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            bin_dir = root / "bin"
            (bin_dir / "aarch64").mkdir(parents=True)
            module = root / "aarch64-android12-5.10-lkm" / "android12-5.10_kernelsu.ko"
            module.parent.mkdir()
            header = bytearray(64)
            header[:7] = b"\x7fELF\x02\x01\x01"
            struct.pack_into("<HH", header, 16, 1, assets.MACHINES["aarch64"])
            signature = "a" * 64
            module.write_bytes(
                header + b"vermagic=5.10.100-android12-1 SMP\x00" + signature.encode() + b"\x00"
            )
            assets.validate_elf(module, "aarch64", "android12-5.10", signature)
            with self.assertRaisesRegex(ValueError, "expected x86_64"):
                assets.validate_elf(module, "x86_64", "android12-5.10", signature)
            with self.assertRaisesRegex(ValueError, "certificate hash"):
                assets.validate_elf(module, "aarch64", "android12-5.10", "b" * 64)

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
            self.assertIn("android17-6.18_kernelsu.ko", errors.getvalue())
            self.assertEqual(list((bin_dir / "aarch64").iterdir()), [])


if __name__ == "__main__":
    unittest.main()
