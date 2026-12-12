# Builds an ARM64 manager preview, optionally with the complete ARM64 LKM matrix.
[CmdletBinding()]
param(
    [string]$ToolRoot = (Join-Path $env:LOCALAPPDATA 'TingSu-build'),
    [string]$LkmArtifacts,
    [switch]$KsuinitOnly,
    [switch]$Test
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $ToolRoot 'android-sdk' }
$catalog = Join-Path $repo 'manager/gradle/libs.versions.toml'
$ndkVersion = (Select-String -LiteralPath $catalog -Pattern '^ndk\s*=\s*"([^"]+)"').Matches[0].Groups[1].Value
$ndk = Join-Path $sdk "ndk/$ndkVersion"
$llvm = Join-Path $ndk 'toolchains/llvm/prebuilt/windows-x86_64'
$clang = Join-Path $llvm 'bin/aarch64-linux-android26-clang.cmd'
$aapt = Join-Path $sdk 'build-tools/37.0.0/aapt.exe'
$apksigner = Join-Path $sdk 'build-tools/37.0.0/apksigner.bat'
$portableRust = Join-Path $ToolRoot 'rust-1.100.1/bin'
$cargo = Join-Path $portableRust 'cargo.exe'
$gradle = Join-Path $ToolRoot 'gradle-9.9.3/bin/gradle.bat'
if (!(Test-Path -LiteralPath $gradle)) { $gradle = Join-Path $repo 'manager/gradlew.bat' }
if (Test-Path -LiteralPath $cargo) {
    $mingw = Join-Path (Split-Path -Parent $portableRust) 'lib/rustlib/x86_64-pc-windows-gnu/bin/self-contained'
    $hostTools = Join-Path $ToolRoot 'win-gnu-tools/mingw64'
    $env:Path = "$portableRust;$mingw;$hostTools/bin;$env:Path"
    if (Test-Path -LiteralPath (Join-Path $hostTools 'include/stdlib.h')) {
        $env:CC_x86_64_pc_windows_gnu = Join-Path $llvm 'bin/clang.exe'
        $env:AR_x86_64_pc_windows_gnu = Join-Path $llvm 'bin/llvm-ar.exe'
        $env:CC_SHELL_ESCAPED_FLAGS = '1'
        $hostHeaders = (Join-Path $hostTools 'include').Replace('\', '/')
        $env:CFLAGS_x86_64_pc_windows_gnu = "--target=x86_64-w64-windows-gnu -isystem `"$hostHeaders`""
    }
} else {
    $cargo = (Get-Command cargo.exe).Source
}

foreach ($tool in @($clang, $aapt, $apksigner, $gradle)) {
    if (!(Test-Path -LiteralPath $tool -PathType Leaf)) { throw "Required build tool not found: $tool" }
}
if (!(Test-Path -LiteralPath (Join-Path $sdk 'platforms/android-37.2/package.xml'))) {
    throw 'Install platforms/android-37.2 with Android SDK Manager and review its license first.'
}

$env:ANDROID_HOME = $sdk
$env:ANDROID_NDK_HOME = $ndk
if (!$env:JAVA_HOME) { $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent (Get-Command javac.exe).Source) }
if (!$env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME = Join-Path $ToolRoot 'gradle-cache' }
if (!$env:CARGO_HOME) { $env:CARGO_HOME = Join-Path $ToolRoot 'cargo-preview' }
$env:CARGO_NET_GIT_FETCH_WITH_CLI = 'true'
$gitIndex = [int]$env:GIT_CONFIG_COUNT
Set-Item -LiteralPath "Env:GIT_CONFIG_KEY_$gitIndex" -Value 'http.sslBackend'
Set-Item -LiteralPath "Env:GIT_CONFIG_VALUE_$gitIndex" -Value 'schannel'
$env:GIT_CONFIG_COUNT = [string]($gitIndex + 1)
$env:CARGO_TARGET_DIR = Join-Path $repo 'target'
$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $clang
$env:CC_aarch64_linux_android = $clang
$env:CXX_aarch64_linux_android = Join-Path $llvm 'bin/aarch64-linux-android26-clang++.cmd'
$env:AR_aarch64_linux_android = Join-Path $llvm 'bin/llvm-ar.exe'
$env:LIBCLANG_PATH = Join-Path $llvm 'bin'
$env:KSU_LKM_BOOTSTRAP_CC = Join-Path $llvm 'bin/clang.exe'
$env:BINDGEN_EXTRA_CLANG_ARGS_aarch64_linux_android = "--target=aarch64-linux-android26 --sysroot=`"$llvm/sysroot`" -I`"$llvm/sysroot/usr/include/aarch64-linux-android`""
$env:KSU_PACKAGE_NAME = 'ft.ting'
$env:ORG_GRADLE_PROJECT_KSU_PACKAGE_NAME = $env:KSU_PACKAGE_NAME
$jni = Join-Path $repo 'manager/app/build/tingsu-preview-jni'
$jniArm64 = Join-Path $jni 'arm64-v8a'
$gradleOptions = @('-p', (Join-Path $repo 'manager'), '-PTINGSU_PREVIEW_ABI=arm64-v8a', "-PTINGSU_PREVIEW_JNI_LIBS=$jni", '--console=plain', '--max-workers=1', '-Pkotlin.compiler.execution.strategy=in-process', '-Dorg.gradle.vfs.watch=false', '-Dorg.gradle.jvmargs=-Xmx1792m -Dfile.encoding=UTF-8')

function Build-Ksuinit {
    # The static Android libc in r30 exports Rust symbols already in libstd.
    $initNdk = Join-Path $sdk 'ndk/29.0.14206865'
    $initTools = Join-Path $initNdk 'toolchains/llvm/prebuilt/windows-x86_64/bin'
    $initClang = Join-Path $initTools 'aarch64-linux-android26-clang.cmd'
    if (!(Test-Path -LiteralPath $initClang -PathType Leaf)) {
        throw 'Install Android NDK 29.0.14206865 in the local SDK to build static ksuinit.'
    }
    $resourceDir = & $initClang --print-resource-dir
    if ($LASTEXITCODE) { throw 'Cannot find NDK r29 compiler resources.' }
    $builtins = Join-Path $resourceDir 'lib/linux/libclang_rt.builtins-aarch64-android.a'
    if (!(Test-Path -LiteralPath $builtins -PathType Leaf)) { throw "Missing $builtins" }

    $oldFlags = $env:CARGO_ENCODED_RUSTFLAGS
    try {
        $env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $initClang
        $env:CC_aarch64_linux_android = $initClang
        $env:CARGO_ENCODED_RUSTFLAGS = @(
            '-C', 'target-feature=+crt-static',
            '-C', 'link-arg=-Wl,-z,max-page-size=16384',
            '-C', 'link-arg=-Wno-unused-command-line-argument',
            '-C', "link-arg=$builtins"
        ) -join [char]31
        & $cargo build --locked --package ksuinit --target aarch64-linux-android --release -j 2
        if ($LASTEXITCODE) { throw 'ARM64 static ksuinit build failed.' }
    } finally {
        $env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $clang
        $env:CC_aarch64_linux_android = $clang
        $env:CARGO_ENCODED_RUSTFLAGS = $oldFlags
    }
}

if ($KsuinitOnly -and ($LkmArtifacts -or $Test)) {
    throw '-KsuinitOnly cannot be combined with -LkmArtifacts or -Test.'
}
if ($LkmArtifacts) { $LkmArtifacts = (Resolve-Path -LiteralPath $LkmArtifacts).Path }

Push-Location -LiteralPath $repo
try {
    if ($LkmArtifacts) {
        $androidUser = if ($env:ANDROID_USER_HOME) { $env:ANDROID_USER_HOME } else { Join-Path $env:USERPROFILE '.android' }
        $debugKey = Join-Path $androidUser 'debug.keystore'
        if (!(Test-Path -LiteralPath $debugKey -PathType Leaf)) {
            throw "Missing Android debug keystore: $debugKey. Run the preview build once to generate it."
        }
        $cert = Join-Path $env:CARGO_TARGET_DIR 'tingsu-debug-cert.der'
        New-Item -Path $env:CARGO_TARGET_DIR -ItemType Directory -Force | Out-Null
        & (Join-Path $env:JAVA_HOME 'bin/keytool.exe') -exportcert -alias androiddebugkey -keystore $debugKey -storepass android -file $cert
        if ($LASTEXITCODE) { throw 'Cannot export the manager debug certificate.' }
        $certHash = (Get-FileHash -LiteralPath $cert -Algorithm SHA256).Hash.ToLowerInvariant()
        & python scripts/prepare_ksud_assets.py stage --lkm-artifacts $LkmArtifacts --arch aarch64 --package-name $env:KSU_PACKAGE_NAME --cert-hash $certHash --verify-only
        if ($LASTEXITCODE) { throw 'Incomplete or incompatible ARM64 LKM artifacts.' }
    }
    if ($KsuinitOnly -or $LkmArtifacts) {
        Build-Ksuinit
        $initArtifacts = Join-Path $env:CARGO_TARGET_DIR 'tingsu-ksuinit'
        $initArtifact = Join-Path $initArtifacts 'ksuinit-aarch64'
        New-Item -Path $initArtifact -ItemType Directory -Force | Out-Null
        Copy-Item -LiteralPath 'target/aarch64-linux-android/release/ksuinit' -Destination (Join-Path $initArtifact 'ksuinit') -Force
        if ($KsuinitOnly) {
            & python scripts/prepare_ksud_assets.py stage --ksuinit-artifacts $initArtifacts --arch aarch64 --verify-only
            if ($LASTEXITCODE) { throw 'Invalid static ksuinit binary.' }
            Get-Item -LiteralPath (Join-Path $initArtifact 'ksuinit')
            return
        }
        & python scripts/prepare_ksud_assets.py stage --lkm-artifacts $LkmArtifacts --ksuinit-artifacts $initArtifacts --arch aarch64 --package-name $env:KSU_PACKAGE_NAME --cert-hash $certHash
        if ($LASTEXITCODE) { throw 'Cannot prepare the full ARM64 ksud payload.' }
    }
    $versionName = & python scripts/tingsu_version.py --preview
    if ($LASTEXITCODE) { throw 'Cannot determine the TingSu preview version.' }
    $env:TINGSU_VERSION_BASE = $versionName -replace '-[0-9a-f]{12,40}$', ''
    & $cargo build --locked --package ksud --target aarch64-linux-android --release -j 2
    if ($LASTEXITCODE) { throw 'ARM64 ksud build failed.' }
    New-Item -Path $jniArm64 -ItemType Directory -Force | Out-Null
    Copy-Item -LiteralPath 'target/aarch64-linux-android/release/ksud' -Destination (Join-Path $jniArm64 'libksud.so') -Force

    & $gradle @gradleOptions :app:assembleDebug
    if ($LASTEXITCODE) { throw 'Manager APK build failed.' }
    $outputDir = Join-Path $repo 'manager/app/build/outputs/apk/debug'
    $meta = Get-Content -LiteralPath (Join-Path $outputDir 'output-metadata.json') -Raw | ConvertFrom-Json
    $output = $meta.elements | Select-Object -First 1
    $apk = Join-Path $outputDir $output.outputFile
    $badging = & $aapt dump badging $apk
    if ($LASTEXITCODE -or
        $output.versionName -ne $versionName -or
        -not ($badging -match "^package: name='ft\.ting'.*versionName='$([regex]::Escape($versionName))'") -or
        -not ($badging -match "^application-label:'TingSu'\s*$") -or
        -not ($badging -match "^native-code: 'arm64-v8a'\s*$")) {
        throw 'APK package ID, version, label or ABI verification failed.'
    }
    $files = & $aapt list $apk
    if ($LASTEXITCODE) { throw 'Cannot inspect APK contents.' }
    foreach ($lib in 'libksud.so', 'libkernelsu.so', 'libadbroot.so') {
        if ("lib/arm64-v8a/$lib" -notin $files) { throw "APK is missing $lib." }
    }
    $signature = & $apksigner verify --print-certs $apk
    if ($LASTEXITCODE) { throw 'APK signature verification failed.' }
    $signature
    if ($LkmArtifacts -and -not ($signature -match "^(?:V2 Signer:|Signer #1) certificate SHA-256 digest: $certHash\s*$")) {
        throw 'APK signer does not match the embedded LKM certificate hash.'
    }
    $dist = Join-Path $repo 'dist'
    New-Item -Path $dist -ItemType Directory -Force | Out-Null
    $suffix = if ($LkmArtifacts) { 'arm64-v8a-lkm-debug' } else { 'arm64-v8a-debug' }
    $published = Join-Path $dist "TingSu_$($output.versionName)_$($output.versionCode)-$suffix.apk"
    Copy-Item -LiteralPath $apk -Destination $published -Force
    $checksum = Get-FileHash -LiteralPath $published -Algorithm SHA256
    $checksum
    "$($checksum.Hash.ToLowerInvariant())  $([IO.Path]::GetFileName($published))" |
        Set-Content -LiteralPath "$published.sha256" -Encoding ascii
    if ($Test) {
        & $gradle @gradleOptions :app:testDebugUnitTest
        if ($LASTEXITCODE) { throw "Unit tests failed; APK is available at $published" }
    }
} finally {
    Pop-Location
}
