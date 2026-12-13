import unittest

from tingsu_version import select_tag


class VersionTest(unittest.TestCase):
    seed = 'v0.0.1-001'
    sha = 'cb66e1227055'
    first = f'v0.0.1-001-{sha}'
    second = f'v0.0.2-002-{sha}'

    def test_first_release_ignores_upstream_tags(self):
        tags = ['v3.1.0', 'v0.0.1-rc-101-0123456789ab', 'v0.0.1-008']
        self.assertEqual(select_tag(self.seed, self.sha, tags), self.first)

    def test_stable_after_test_on_same_commit(self):
        self.assertEqual(select_tag(self.seed, self.sha, [self.first]), self.second)
        tags = [self.first, self.second]
        self.assertEqual(select_tag(self.seed, self.sha, tags, self.second), self.second)
        self.assertEqual(select_tag(self.seed, self.sha, tags, preview=True), self.second)
        self.assertEqual(select_tag(self.seed, '0123456789ab', tags), 'v0.0.3-003-0123456789ab')

    def test_stable_tag_must_be_next_and_match_head(self):
        for tag in [self.first, 'v0.0.1-003-cb66e1227055', 'v0.0.1-002-000000000000']:
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                select_tag(self.seed, self.sha, ['v0.0.1-001-000000000000', tag], tag)

    def test_artifact_only_tags_share_the_release_counter(self):
        test_tag = f'test/{self.first}'
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag], test_tag), test_tag)
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag]), f'v0.0.1-002-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag], preview=True), self.first)

    def test_decimal_rollover_and_new_series(self):
        tags = ['v0.0.1-009-000000000000']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-010-{self.sha}')
        self.assertEqual(select_tag('v0.0.2-001', self.sha, tags), f'v0.0.2-010-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, ['v0.0.1-999-000000000000']),
                         f'v0.0.2-1000-{self.sha}')

    def test_local_delivery_records_reserve_numbers_without_triggering_builds(self):
        local = f'local-test/v0.0.1-012-{self.sha}'
        stable = f'v0.0.1-013-{self.sha}'
        self.assertEqual(select_tag(self.seed, self.sha, [local]), stable)
        self.assertEqual(select_tag(self.seed, self.sha, [local, stable], stable), stable)
        self.assertEqual(select_tag(self.seed, self.sha, [local], preview=True), local.split('/')[1])
        with self.assertRaises(ValueError):
            select_tag(self.seed, self.sha, [local], local)

    def test_interleaved_test_and_stable_releases_share_the_serial(self):
        tags = ['v0.0.1-013-225b03be5cd8']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-014-{self.sha}')
        tags.append(select_tag(self.seed, self.sha, tags))
        test = 'test/v0.0.2-015-0123456789ab'
        self.assertEqual(select_tag(self.seed, '0123456789ab', tags, test=True), test)
        self.assertEqual(select_tag(self.seed, '0123456789ab', [*tags, test], pushed_tag=test), test)
        self.assertEqual(select_tag(self.seed, '0123456789ab', [*tags, test]),
                         'v0.0.3-016-0123456789ab')

    def test_formal_release_carries_at_nine(self):
        for previous, upcoming in [('v0.0.9', 'v0.1.0'), ('v0.9.9', 'v1.0.0')]:
            with self.subTest(previous=previous):
                tags = [f'{previous}-025-0123456789ab']
                stable = f'{upcoming}-026-{self.sha}'
                self.assertEqual(select_tag(self.seed, self.sha, tags), stable)
                self.assertEqual(select_tag(self.seed, self.sha, [*tags, stable], pushed_tag=stable), stable)
                self.assertEqual(select_tag(self.seed, self.sha, tags, test=True),
                                 f'test/{previous}-026-{self.sha}')

    def test_failed_build_reserves_only_the_serial(self):
        failed = f'v0.0.2-014-{self.sha}'
        tags = ['v0.0.1-013-225b03be5cd8', failed, f'failed-release/{failed}']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-015-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, tags, preview=True), f'v0.0.1-015-{self.sha}')
