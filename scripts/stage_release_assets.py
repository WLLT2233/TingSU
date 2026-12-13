"""Stage only the verified Manager APK and the full standalone release matrix."""

import argparse
import hashlib
from pathlib import Path
import shutil
from zipfile import ZIP_DEFLATED, ZipFile

from prepare_ksud_assets import KMIS

KSUD_TARGETS = (
    'aarch64-linux-android', 'x86_64-linux-android', 'riscv64-linux-android',
    'x86_64-pc-windows-gnu', 'x86_64-apple-darwin', 'aarch64-apple-darwin',
    'aarch64-unknown-linux-musl', 'x86_64-unknown-linux-musl',
)
KSUINIT_ARCHES = ('aarch64', 'x86_64', 'riscv64')


def sha256(path):
    with path.open('rb') as data:
        return hashlib.file_digest(data, 'sha256').hexdigest()


def stage(artifacts, output, version):
    apks = list((artifacts / 'manager').glob('*.apk'))
    if len(apks) != 1:
        raise ValueError(f'Expected one verified Manager APK, found {len(apks)}')
    apk, = apks
    checksum = apk.with_suffix('.apk.sha256')
    if checksum.read_text(encoding='ascii').strip() != f'{sha256(apk)}  {apk.name}':
        raise ValueError(f'APK does not match the verified checksum: {apk.name}')
    files = {apk.name: apk, checksum.name: checksum}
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
    with ZipFile(output / 'manager-r8-mappings.zip', 'w', compression=ZIP_DEFLATED) as archive:
        for path in sorted(mappings.rglob('*')):
            if path.is_file():
                archive.write(path, path.relative_to(mappings))
    sums = ''.join(f'{sha256(path)}  {path.name}\n' for path in sorted(output.iterdir()))
    (output / 'SHA256SUMS').write_text(sums, encoding='ascii', newline='\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('artifacts', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('version')
    args = parser.parse_args()
    try:
        stage(args.artifacts, args.output, args.version)
    except (OSError, ValueError) as error:
        parser.error(str(error))


if __name__ == '__main__':
    main()
