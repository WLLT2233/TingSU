"""Select a TingSu release tag without creating a tag or changing the checkout."""

import argparse
import re
import subprocess
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
TEST_PREFIX = 'test/'
# Records an already delivered local APK without starting a remote build.
LOCAL_TEST_PREFIX = 'local-test/'
# Reserves a serial for an unpublished CI attempt without advancing the stable version.
FAILED_RELEASE_PREFIX = 'failed-release/'
TAG_PATTERN = re.compile(r'v([0-9]+)\.([0-9]+)\.([0-9]+)-([0-9]+)-([0-9a-f]{4,40})')


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT, text=True).strip()


def select_tag(seed, revision, tags, pushed_tag=None, preview=False, test=False, tags_on_head=()):
    match = re.fullmatch(r'v([0-9]+)\.([0-9]+)\.([0-9]+)-1', seed)
    if not match:
        raise ValueError('kernel/TINGSU_VERSION must start a series, e.g. v1.0.0-1')
    first_series = tuple(map(int, match.groups()))
    tags_on_head = set(tags_on_head)
    latest = 0
    current = None
    stable_series = None
    abandoned = {tag.removeprefix(FAILED_RELEASE_PREFIX) for tag in tags if tag.startswith(FAILED_RELEASE_PREFIX)}
    for tag in tags:
        if tag == pushed_tag or tag in abandoned:
            continue
        name = tag.removeprefix(TEST_PREFIX).removeprefix(LOCAL_TEST_PREFIX).removeprefix(FAILED_RELEASE_PREFIX)
        found = TAG_PATTERN.fullmatch(name)
        if not found:
            continue
        series = tuple(map(int, found.groups()[:3]))
        number = int(found[4])
        if number < 1:
            continue
        latest = max(latest, number)
        if (preview and series >= first_series and tag in tags_on_head
                and not tag.startswith(FAILED_RELEASE_PREFIX)
                and (current is None or number > current[0])):
            current = (number, series)
        if tag == name and (stable_series is None or series > stable_series):
            stable_series = series

    is_test = test or bool(pushed_tag and pushed_tag.startswith(TEST_PREFIX))
    series = first_series
    if current:
        number, series = current
    elif stable_series:
        major, minor, patch_number = stable_series
        if not is_test and not preview:
            minor_carry, patch_number = divmod(patch_number + 1, 10)
            major_carry, minor = divmod(minor + minor_carry, 10)
            major += major_carry
        series = max(first_series, (major, minor, patch_number))
    major, minor, patch = series
    prefix = TEST_PREFIX if is_test else ''
    serial = number if current else latest + 1
    tag = f'{prefix}v{major}.{minor}.{patch}-{serial}-{revision}'
    if pushed_tag is not None and pushed_tag != tag:
        raise ValueError(f'The next release tag must be {tag}')
    return tag


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--pushed-tag', help='Validate an existing stable or test tag')
    mode.add_argument('--test-tag', action='store_true', help='Select the next artifact-only test tag')
    mode.add_argument('--preview', action='store_true', help='Reuse an existing version on HEAD')
    args = parser.parse_args()
    if git('rev-parse', '--is-shallow-repository') != 'false':
        parser.error('Fetch the full commit history and tags before building')
    seed = (ROOT / 'kernel/TINGSU_VERSION').read_text(encoding='ascii').strip()
    try:
        print(select_tag(seed, git('rev-parse', '--short', 'HEAD'), git('tag', '--list').splitlines(),
                         args.pushed_tag, args.preview, args.test_tag,
                         git('tag', '--points-at', 'HEAD').splitlines() if args.preview else ()))
    except ValueError as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
