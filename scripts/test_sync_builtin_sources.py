import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
from zipfile import ZipFile

import sync_builtin_sources as sync


class BuiltinSourcesTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.upstream = self.root / 'upstream'
        self.checkout = self.root / 'checkout'
        for repo in (self.upstream, self.checkout):
            repo.mkdir()
            sync.git(repo, 'init', '--quiet', '-b', 'main')
            sync.git(repo, 'config', 'user.name', 'TingSU Tests')
            sync.git(repo, 'config', 'user.email', 'tests@example.invalid')
        self.vendor = self.checkout / 'payload'
        self.vendor.mkdir()
        (self.upstream / 'shared').write_text('base\n', encoding='utf-8')
        self.base = self.commit(self.upstream)
        (self.upstream / 'shared').write_text('upstream\n', encoding='utf-8')
        (self.upstream / 'added').write_text('new upstream file\n', encoding='utf-8')
        self.revision = self.commit(self.upstream)
        self.output = self.root / 'source-update.zip'

    def commit(self, repo):
        sync.git(repo, 'add', '.')
        sync.git(repo, 'commit', '--quiet', '-m', 'Fixture')
        return sync.git(repo, 'rev-parse', 'HEAD').decode().strip()

    def build_sources(self, local_contents):
        (self.vendor / 'shared').write_text(local_contents, encoding='utf-8')
        self.commit(self.checkout)
        source = sync.Source('payload', 'example/project', self.base)
        fetch = sync.fetch
        with patch.object(sync, 'fetch', side_effect=lambda directory, url, ref, env: (
            fetch(directory, self.upstream.as_uri(), ref, env)
        )):
            sync.package_sources(self.checkout, (source,), self.output)
        with ZipFile(self.output) as archive:
            return json.loads(archive.read('revisions.json')), archive.read('vendor.patch')

    def test_latest_patch_replays_on_release_commit(self):
        manifest, vendor_patch = self.build_sources('base\n')
        self.assertEqual(manifest['mode'], 'latest')
        self.assertEqual(manifest['sources'][0]['revision'], self.revision)
        self.assertEqual((self.vendor / 'shared').read_text(), 'upstream\n')

        replay = self.root / 'replay'
        sync.git(self.root, 'clone', '--quiet', str(self.checkout), str(replay))
        sync.git(replay, 'apply', '--index', '-', input=vendor_patch)
        self.assertEqual((replay / 'payload' / 'shared').read_text(), 'upstream\n')
        self.assertTrue((replay / 'payload' / 'added').is_file())

    def test_conflict_falls_back_without_partially_synced_files(self):
        manifest, vendor_patch = self.build_sources('local\n')
        self.assertEqual(manifest['mode'], 'vendored')
        self.assertEqual(manifest['sources'][0]['revision'], self.base)
        self.assertEqual(manifest['conflict']['revision'], self.revision)
        self.assertEqual(manifest['conflict']['paths'], ['payload/shared'])
        self.assertEqual(vendor_patch, b'')
        self.assertEqual((self.vendor / 'shared').read_text(), 'local\n')
        self.assertFalse((self.vendor / 'added').exists())
        self.assertFalse(sync.git(self.checkout, 'status', '--porcelain'))


if __name__ == '__main__':
    unittest.main()
