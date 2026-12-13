#!/usr/bin/env bash
# Build the same LKM artifacts as GitHub Actions using Linux Docker.
set -euo pipefail

if [[ $# != 2 ]]; then
    echo "Usage: bash scripts/build-lkm.sh <manager-cert.der> <artifact-directory>" >&2
    exit 2
fi
cert=$(realpath "$1")
if [[ ! -s $cert ]]; then
    echo "Missing manager certificate: $cert" >&2
    exit 1
fi
mkdir -p "$2"
output=$(realpath "$2")
cd "$(dirname "$0")/.."
repo=$(pwd -P)

# Derive the same version and signing inputs as the Actions build.
version=$(python3 scripts/tingsu_version.py --preview)
export TINGSU_VERSION_BASE="${version%-*}"
size=$(wc -c < "$cert")
export KSU_EXPECTED_SIZE
KSU_EXPECTED_SIZE=$(printf '0x%04x' "$size")
read -r KSU_EXPECTED_HASH _ < <(sha256sum "$cert")
export KSU_EXPECTED_HASH
kmis=$(python3 scripts/prepare_ksud_assets.py kmis)

for kmi in $kmis; do
    docker run --rm \
        --mount "type=bind,source=$repo,target=/source,readonly" \
        --mount "type=bind,source=$output,target=/out" \
        --env TINGSU_VERSION_BASE --env KSU_EXPECTED_SIZE --env KSU_EXPECTED_HASH \
        --entrypoint /bin/bash "ghcr.io/ylarod/ddk-min:$kmi-${DDK_RELEASE:-20261202}" \
        -euc '
            git config --global --add safe.directory /source
            git clone --no-local --reference /source --no-checkout /source /tmp/tingsu
            cd /tmp/tingsu
            cp -a /source/kernel /source/uapi .
            if [[ ! -L kernel/include/uapi ]]; then
                git -c core.symlinks=true checkout HEAD -- kernel/include/uapi
            fi
            mkdir -p .github/scripts
            cp /source/.github/scripts/build-ddk-lkm.sh .github/scripts/
            bash .github/scripts/build-ddk-lkm.sh "$1" /out
        ' bash "$kmi"
done
