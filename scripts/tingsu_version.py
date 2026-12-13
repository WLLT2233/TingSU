"""Select a TingSu release tag without creating a tag or changing the checkout."""

import argparse
import re
import subprocess
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
TEST_PREFIX = 'test/'
# Records an already delivered local APK without starting a remote build.
LOCAL_TEST_PREFIX = 'local-test/'


def git(*args):
    return subprocess.check_output(['git', *args], cwd=ROOT, text=True).strip()


def select_tag(seed, revision, tags, pushed_tag=None, preview=False):
    match = re.fullmatch(r'(v[0-9]+\.[0-9]+\.[0-9]+)-001', seed)
    if not match:
        raise ValueError('kernel/TINGSU_VERSION must start a series, e.g. v0.0.1-001')
    series = match[1]
    pattern = re.compile(rf'{re.escape(series)}-([0-9]{{3}})-([0-9a-f]{{12,40}})')
    latest = current = 0
    for tag in tags:
        # A push-triggered stable tag is already present in the checkout.
        if tag == pushed_tag:
            continue
        found = pattern.fullmatch(tag.removeprefix(TEST_PREFIX).removeprefix(LOCAL_TEST_PREFIX))
        if found:
            number = int(found[1])
            latest = max(latest, number)
            if found[2] == revision:
                current = max(current, number)
    number = current if preview and current else latest + 1
    if number > 999:
        raise ValueError(f'{series} has reached 999; start a new series')
    prefix = TEST_PREFIX if pushed_tag and pushed_tag.startswith(TEST_PREFIX) else ''
    tag = f'{prefix}{series}-{number:03d}-{revision}'
    if pushed_tag is not None and pushed_tag != tag:
        raise ValueError(f'The next stable tag must be {tag}')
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
        tag = select_tag(seed, git('rev-parse', '--short=12', 'HEAD'),
                         git('tag', '--list').splitlines(), args.pushed_tag, args.preview)
        print(f'{TEST_PREFIX}{tag}' if args.test_tag else tag)
    except ValueError as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
