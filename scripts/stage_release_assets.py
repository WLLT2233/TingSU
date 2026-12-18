"""Stage only the verified Manager APK and the full standalone release matrix."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
from zipfile import BadZipFile, ZIP_DEFLATED, ZipFile

from prepare_ksud_assets import KMIS

KSUD_TARGETS = (
    'aarch64-linux-android', 'x86_64-linux-android', 'riscv64-linux-android',
    'x86_64-pc-windows-gnu', 'x86_64-apple-darwin', 'aarch64-apple-darwin',
    'aarch64-unknown-linux-musl', 'x86_64-unknown-linux-musl',
)
KSUINIT_ARCHES = ('aarch64', 'x86_64', 'riscv64')
SOURCE_PAYLOADS = {'sui': 'Sui', 'nyazygisk': 'NyaZygisk'}


def sha256(path):
    with path.open('rb') as data:
        return hashlib.file_digest(data, 'sha256').hexdigest()


def stage(artifacts, output, version, *, beta=False):
    apks = list((artifacts / 'manager').glob('*.apk'))
    if len(apks) != 1:
        raise ValueError(f'Expected one verified Manager APK, found {len(apks)}')
    apk, = apks
    if not re.fullmatch(rf'TingSu_{re.escape(version)}_[1-9][0-9]*-release\.apk', apk.name):
        raise ValueError(f'APK filename does not match the release version: {apk.name}')
    checksum = apk.with_suffix('.apk.sha256')
    digest = sha256(apk)
    if checksum.read_text(encoding='ascii').strip() != f'{digest}  {apk.name}':
        raise ValueError(f'APK does not match the verified checksum: {apk.name}')
    apk_name = apk.name.removesuffix('-release.apk') + '-beta.apk' if beta else apk.name
    files = {apk_name: apk}
    for payload in SOURCE_PAYLOADS:
        artifact = f"{payload}-source-update"
        archive = f"{artifact}.zip"
        files[archive] = artifacts / artifact / archive
    for kmi in KMIS:
        for arch in ('aarch64', 'x86_64'):
            name = f'{kmi}_kernelsu.ko'
            files[f'lkm-{version}-{arch}-{name}'] = artifacts / f'{arch}-{kmi}-lkm' / name
    for target in KSUD_TARGETS:
        binary = 'ksud.exe' if target == 'x86_64-pc-windows-gnu' else 'ksud'
        name = f'ksud-{target}' + Path(binary).suffix
        files[name] = artifacts / f'ksud-{target}' / binary
    for arch in KSUINIT_ARCHES:
        name = f'ksuinit-{arch}'
        files[name] = artifacts / name / 'ksuinit'
    mappings = artifacts / 'mappings'
    for path in [*files.values(), mappings / 'mapping.txt']:
        if not path.is_file() or not path.stat().st_size:
            raise ValueError(f'Missing or empty release artifact: {path}')

    output.mkdir()
    for name, source in files.items():
        shutil.copyfile(source, output / name)
    (output / f'{apk_name}.sha256').write_text(f'{digest}  {apk_name}\n', encoding='ascii', newline='\n')
    with ZipFile(output / 'manager-r8-mappings.zip', 'w', compression=ZIP_DEFLATED) as archive:
        for path in sorted(mappings.rglob('*')):
            if path.is_file():
                archive.write(path, path.relative_to(mappings))
    sums = ''.join(f'{sha256(path)}  {path.name}\n' for path in sorted(output.iterdir()))
    (output / 'SHA256SUMS').write_text(sums, encoding='ascii', newline='\n')


def release_body(notes, assets, version):
    lines = [notes.read_text(encoding='utf-8').rstrip(), '', '## 内置组件源码 / Built-in component sources', '']
    release_sha = version.rsplit('-', 1)[-1]
    for payload, name in SOURCE_PAYLOADS.items():
        filename = f'{payload}-source-update.zip'
        with ZipFile(assets / filename) as archive:
            try:
                manifest = json.loads(archive.read('revisions.json'))
                archive.getinfo('vendor.patch')
            except KeyError as error:
                raise ValueError(f'Missing source metadata in {filename}') from error
        if not manifest.get('tingsu', '').startswith(release_sha):
            raise ValueError(f'{filename} does not match the TingSU release commit')
        revision = manifest['sources'][0]['revision']
        if manifest['mode'] == 'latest':
            lines.append(f'- **{name}** 同步上游 / Synced upstream `{revision}`。')
        elif manifest['mode'] == 'vendored':
            conflict = manifest['conflict']
            lines.append(f'- **{name}** 合并冲突，使用仓库内版本 / Merge conflict, built vendored revision `{revision}`。')
            lines.append(f'  - 尝试同步 / Attempted `{conflict["repo"]}@{conflict["revision"]}`。')
            files = ', '.join(f'`{path}`' for path in conflict['paths'])
            lines.append(f'  - 冲突路径 / Conflicting paths {files}')
        else:
            raise ValueError(f'Unknown source mode in {filename}')
    lines.extend(['', '完整提交清单和补丁见 `*-source-update.zip`。 See `*-source-update.zip` for revisions and patches.'])
    return '\n'.join(lines) + '\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('artifacts', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('version')
    parser.add_argument('--beta', action='store_true', help='Name the signed APK as a Beta download')
    parser.add_argument('--notes', type=Path)
    args = parser.parse_args()
    try:
        stage(args.artifacts, args.output, args.version, beta=args.beta)
        if args.notes:
            body = release_body(args.notes, args.output, args.version)
            (args.output.parent / 'release-body.md').write_text(body, encoding='utf-8', newline='\n')
    except (OSError, ValueError, BadZipFile) as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
