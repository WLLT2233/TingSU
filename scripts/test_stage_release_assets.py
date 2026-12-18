import hashlib
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from zipfile import ZipFile

from stage_release_assets import KSUINIT_ARCHES, KSUD_TARGETS, KMIS, release_body, stage


class ReleaseAssetsTest(unittest.TestCase):
    version = 'v1.0.0-21-01234567'
    apk = f'TingSu_{version}_32827-release.apk'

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
        for payload in ('sui', 'nyazygisk'):
            source_zip = self.inputs / f'{payload}-source-update' / f'{payload}-source-update.zip'
            source_zip.parent.mkdir()
            manifest = {
                'tingsu': '0123456789ab' + '0' * 28,
                'mode': 'vendored' if payload == 'sui' else 'latest',
                'sources': [{'revision': '1' * 40}],
            }
            if payload == 'sui':
                manifest['conflict'] = {
                    'repo': 'XiaoTong6666/Sui',
                    'revision': '2' * 40,
                    'paths': ['userspace/sui/example.txt'],
                }
            with ZipFile(source_zip, 'w') as archive:
                archive.writestr('revisions.json', json.dumps(manifest))
                archive.writestr('vendor.patch', b'')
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
        self.assertEqual(len(list(self.output.iterdir())), 35)
        self.assertEqual(len(list(self.output.glob('*.ko'))), 18)
        for generation in ('kg5', 'kg6'):
            self.assertEqual(len(list(self.output.glob(f'*-android17-6.18-{generation}_kernelsu.ko'))), 2)
        self.assertTrue((self.output / 'ksud-x86_64-pc-windows-gnu.exe').is_file())
        self.assertTrue((self.output / self.apk).is_file())
        self.assertFalse(list(self.output.glob('*-beta.apk')))
        self.assertFalse((self.output / 'intermediate.apk').exists())
        with ZipFile(self.output / 'manager-r8-mappings.zip') as mappings:
            self.assertEqual(mappings.read('mapping.txt'), b'fixture')
        self.assertEqual(len((self.output / 'SHA256SUMS').read_text().splitlines()), 34)

    def test_beta_relabels_verified_apk_and_both_checksums_without_modifying_it(self):
        stage(self.inputs, self.output, self.version, beta=True)
        name = self.apk.replace('-release.apk', '-beta.apk')
        original = self.inputs / 'manager' / self.apk
        self.assertEqual((self.output / name).read_bytes(), original.read_bytes())
        digest = hashlib.sha256(original.read_bytes()).hexdigest()
        line = f'{digest}  {name}'
        self.assertEqual((self.output / f'{name}.sha256').read_text().strip(), line)
        checksums = (self.output / 'SHA256SUMS').read_text().splitlines()
        self.assertIn(line, checksums)
        checksum_digest = hashlib.sha256((self.output / f'{name}.sha256').read_bytes()).hexdigest()
        self.assertIn(f'{checksum_digest}  {name}.sha256', checksums)
        self.assertFalse((self.output / self.apk).exists())
        self.assertFalse(any(self.apk in line for line in checksums))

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

    def test_rejects_an_apk_with_a_different_version(self):
        (self.inputs / 'manager' / self.apk).rename(self.inputs / 'manager/TingSu_v1.0.0-021-01234567_32827-release.apk')
        with self.assertRaisesRegex(ValueError, 'filename does not match the release version'):
            stage(self.inputs, self.output, self.version)

    def test_release_body_identifies_fallback_and_synced_components(self):
        notes = self.root / 'notes.md'
        text = '## 中文\n\n新功能\n\n## English\n\nNew features\n'
        notes.write_text(text, encoding='utf-8')
        stage(self.inputs, self.output, self.version)

        body = release_body(notes, self.output, self.version)

        self.assertTrue(body.startswith(text))
        self.assertIn('**Sui** 合并冲突', body)
        self.assertIn('userspace/sui/example.txt', body)
        self.assertIn('XiaoTong6666/Sui@' + '2' * 40, body)
        self.assertIn('**NyaZygisk** 同步上游', body)
        with self.assertRaisesRegex(ValueError, 'does not match'):
            release_body(notes, self.output, 'v0.0.1-013-000000000000')


if __name__ == '__main__':
    unittest.main()
