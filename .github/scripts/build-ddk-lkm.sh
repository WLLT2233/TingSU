#!/usr/bin/env bash
set -euo pipefail

kmi=$1
# Split KMI generations use separate images and artifacts but share a source path.
source_kmi=${kmi%-kg*}
output=$(realpath -m "$2")
cd "$(dirname "$0")/../../kernel"

args=()
for name in KSU_PACKAGE_NAME KSU_EXPECTED_SIZE KSU_EXPECTED_HASH; do
    if [[ -n ${!name:-} ]]; then
        args+=("$name=${!name}")
    else
        # An exported empty value would suppress Kbuild defaults.
        unset "$name"
    fi
done
if [[ ${GITHUB_EVENT_NAME:-} == pull_request ]]; then
    args+=(KSU_IS_PR_BUILD=1)
fi

save_module() {
    local artifact="$output/$1-$kmi-lkm"
    mkdir -p "$artifact"
    llvm-strip -d kernelsu.ko -o "$artifact/${kmi}_kernelsu.ko"
}

CONFIG_KSU=m CC=clang make "${args[@]}"
save_module aarch64
make clean

unset CROSS_COMPILE
export ARCH=x86_64
export KDIR="/opt/ddk/kdir-x64/$source_kmi"
(
    cd "/opt/ddk/src/$source_kmi"

    # Apply the DDK modpost adjustments to the fresh x86 kernel tree.
    modpost=scripts/mod/modpost.c
    sed -i -E 's/^([[:space:]]*)check_exports\(mod\);/\1\/\/ check_exports(mod);/' "$modpost"
    sed -i -E 's/^([[:space:]]*)s->module = exp->module;/\1\/\/ s->module = exp->module;/' "$modpost"
    sed -i 's/^static void check_exports(/static void __attribute__((unused)) check_exports(/' "$modpost"
    sed -i 's/__version_ext_names\\") =\\n/__version_ext_names\\") = \\"\\"\\n/' "$modpost"

    make O="$KDIR" gki_defconfig
    scripts/config --file "$KDIR/.config" -d LTO_CLANG -e LTO_NONE \
        -d LTO_CLANG_THIN -d LTO_CLANG_FULL -d THINLTO
    if [[ $source_kmi == android16-6.12 || $source_kmi == android17-6.18 ]]; then
        scripts/config --file "$KDIR/.config" -e CONFIG_CFI_ICALL_NORMALIZE_INTEGERS
    fi
    make O="$KDIR" modules_prepare
    make O="$KDIR" security/selinux/built-in.a
)

module_dir=$(pwd -P)
module_args=("M=$module_dir")
if [[ $source_kmi == android17-6.18 ]]; then
    module_args+=("MO=$module_dir")
else
    module_args+=("src=$module_dir")
fi

make -C "$KDIR" "${module_args[@]}" compile_commands.json modules \
    CONFIG_KSU=m CONFIG_KSU_X86_PATCH_SYSCALL_DISPATCHER=y "${args[@]}"
save_module x86_64
