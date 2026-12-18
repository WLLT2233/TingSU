import unittest

from tingsu_version import select_tag


class VersionTest(unittest.TestCase):
    seed = 'v0.0.1-1'
    sha = 'cb66e122'
    first = f'v0.0.1-1-{sha}'
    second = f'v0.0.2-2-{sha}'

    def test_first_release_ignores_upstream_tags(self):
        tags = ['v3.1.0', 'v0.0.1-rc-101-0123456789ab', 'v0.0.1-008']
        self.assertEqual(select_tag(self.seed, self.sha, tags), self.first)

    def test_stable_after_test_on_same_commit(self):
        self.assertEqual(select_tag(self.seed, self.sha, [self.first]), self.second)
        tags = [self.first, self.second]
        self.assertEqual(select_tag(self.seed, self.sha, tags, self.second), self.second)
        self.assertEqual(select_tag(self.seed, self.sha, tags, preview=True, tags_on_head=tags), self.second)
        self.assertEqual(select_tag(self.seed, '012345678', tags), 'v0.0.3-3-012345678')

    def test_stable_tag_must_be_next_and_match_head(self):
        for tag in [self.first, 'v0.0.2-3-cb66e122', 'v0.0.2-2-00000000', 'v0.0.2-002-cb66e122']:
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                select_tag(self.seed, self.sha, ['v0.0.1-001-000000000000', tag], tag)

    def test_artifact_only_tags_share_the_release_counter(self):
        test_tag = f'test/{self.first}'
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag], test_tag), test_tag)
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag]), f'v0.0.1-2-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, [test_tag], preview=True, tags_on_head=[test_tag]), self.first)

    def test_decimal_rollover_and_new_series(self):
        tags = ['v0.0.1-009-000000000000']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-10-{self.sha}')
        self.assertEqual(select_tag('v0.0.2-1', self.sha, tags), f'v0.0.2-10-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, ['v0.0.1-999-000000000000']),
                         f'v0.0.2-1000-{self.sha}')

    def test_local_delivery_records_reserve_numbers_without_triggering_builds(self):
        local = f'local-test/v0.0.1-12-{self.sha}'
        stable = f'v0.0.1-13-{self.sha}'
        self.assertEqual(select_tag(self.seed, self.sha, [local]), stable)
        self.assertEqual(select_tag(self.seed, self.sha, [local, stable], stable), stable)
        self.assertEqual(select_tag(self.seed, self.sha, [local], preview=True, tags_on_head=[local]), local.split('/')[1])
        with self.assertRaises(ValueError):
            select_tag(self.seed, self.sha, [local], local)

    def test_interleaved_test_and_stable_releases_share_the_serial(self):
        tags = ['v0.0.1-013-225b03be5cd8']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-14-{self.sha}')
        tags.append(select_tag(self.seed, self.sha, tags))
        test = 'test/v0.0.2-15-0123456789ab'
        self.assertEqual(select_tag(self.seed, '0123456789ab', tags, test=True), test)
        self.assertEqual(select_tag(self.seed, '0123456789ab', [*tags, test], pushed_tag=test), test)
        self.assertEqual(select_tag(self.seed, '0123456789ab', [*tags, test]),
                         'v0.0.3-16-0123456789ab')

    def test_formal_release_carries_at_nine(self):
        for previous, upcoming in [('v0.0.9', 'v0.1.0'), ('v0.9.9', 'v1.0.0')]:
            with self.subTest(previous=previous):
                tags = [f'{previous}-025-0123456789ab']
                stable = f'{upcoming}-26-{self.sha}'
                self.assertEqual(select_tag(self.seed, self.sha, tags), stable)
                self.assertEqual(select_tag(self.seed, self.sha, [*tags, stable], pushed_tag=stable), stable)
                self.assertEqual(select_tag(self.seed, self.sha, tags, test=True),
                                 f'test/{previous}-26-{self.sha}')

    def test_failed_build_reserves_only_the_serial(self):
        failed = f'v0.0.2-14-{self.sha}'
        tags = ['v0.0.1-013-225b03be5cd8', failed, f'failed-release/{failed}']
        self.assertEqual(select_tag(self.seed, self.sha, tags), f'v0.0.2-15-{self.sha}')
        self.assertEqual(select_tag(self.seed, self.sha, tags, preview=True), f'v0.0.1-15-{self.sha}')

    def test_starts_the_new_series_without_resetting_the_historical_counter(self):
        previous = 'v0.0.6-020-cb66e1227055'
        stable = f'v1.0.0-21-{self.sha}'
        self.assertEqual(select_tag('v1.0.0-1', self.sha, [previous]), stable)
        self.assertEqual(select_tag('v1.0.0-1', self.sha, [previous], test=True), f'test/{stable}')
        self.assertEqual(select_tag('v1.0.0-1', self.sha, [previous], preview=True, tags_on_head=[previous]), stable)
        tags = [previous, stable]
        self.assertEqual(select_tag('v1.0.0-1', self.sha, tags, pushed_tag=stable), stable)
        self.assertEqual(select_tag('v1.0.0-1', self.sha, tags, test=True), f'test/v1.0.0-22-{self.sha}')
        self.assertEqual(select_tag('v1.0.0-1', self.sha, tags), f'v1.0.1-22-{self.sha}')

    def test_preview_reuses_only_tags_that_point_to_head(self):
        old = 'v1.0.0-21-cb66e1227'
        self.assertEqual(select_tag('v1.0.0-1', self.sha, [old], preview=True), f'v1.0.0-22-{self.sha}')
        self.assertEqual(select_tag('v1.0.0-1', self.sha, [old], preview=True, tags_on_head=[old]), f'v1.0.0-21-{self.sha}')
