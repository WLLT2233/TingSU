import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from stage_release_assets import KSUINIT_ARCHES, KSUD_TARGETS, KMIS, stage


class ReleaseAssetsTest(unittest.TestCase):
    version = 'v0.0.1-013-0123456789ab'
    apk = 'TingSu.apk'

    def setUp(self):
        temporary = TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.inputs = self.root / 'artifacts'
        self.output = self.root / 'release-assets'

        def put(name, data=b'fixture'):
            path = self.inputs / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)

        put(f'manager/{self.apk}')
        digest = hashlib.sha256(b'fixture').hexdigest()
        put(f'manager/{self.apk}.sha256', f'{digest}  {self.apk}\n'.encode('ascii'))
        put('intermediate-manager-not-for-install/intermediate.apk')
        put('mappings/mapping.txt')
        for arch in ('aarch64', 'x86_64'):
            for kmi in KMIS:
                put(f'{arch}-{kmi}-lkm/{kmi}_kernelsu.ko')
        for arch in KSUINIT_ARCHES:
            put(f'ksuinit-{arch}/ksuinit')
        for target in KSUD_TARGETS:
            binary = 'ksud.exe' if 'windows' in target else 'ksud'
            put(f'ksud-{target}/{binary}')

    def test_releases_only_complete_verified_assets(self):
        stage(self.inputs, self.output, self.version)
        self.assertEqual(len(list(self.output.iterdir())), 33)
        self.assertEqual(len(list(self.output.glob('*.ko'))), 18)
        for generation in ('kg5', 'kg6'):
            self.assertEqual(len(list(self.output.glob(f'*-android17-6.18-{generation}_kernelsu.ko'))), 2)
        self.assertTrue((self.output / 'ksud-x86_64-pc-windows-gnu.exe').is_file())
        self.assertFalse((self.output / 'intermediate.apk').exists())
        with ZipFile(self.output / 'manager-r8-mappings.zip') as mappings:
            self.assertEqual(mappings.read('mapping.txt'), b'fixture')
        self.assertEqual(len((self.output / 'SHA256SUMS').read_text().splitlines()), 32)

    def test_rejects_a_partial_lkm_matrix(self):
        (self.inputs / 'x86_64-android15-6.6-lkm/android15-6.6_kernelsu.ko').unlink()
        with self.assertRaisesRegex(ValueError, 'Missing or empty.*x86_64-android15-6.6'):
            stage(self.inputs, self.output, self.version)
        self.assertFalse(self.output.exists())

    def test_rejects_an_apk_with_a_bad_digest(self):
        (self.inputs / 'manager' / self.apk).write_bytes(b'modified')
        with self.assertRaisesRegex(ValueError, 'APK does not match'):
            stage(self.inputs, self.output, self.version)
        self.assertFalse(self.output.exists())


if __name__ == '__main__':
    unittest.main()
