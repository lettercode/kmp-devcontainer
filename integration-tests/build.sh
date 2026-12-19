#!/usr/bin/env bash
set -euo pipefail

project_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
build_dir="$project_dir/build"
toolchain_build_dir="$build_dir/toolchain"
artifact_root=${1:-"$build_dir/artifacts"}
if [[ $artifact_root != /* ]]; then
    artifact_root="$project_dir/$artifact_root"
fi
mkdir -p "$artifact_root"
artifact_root=$(cd "$artifact_root" && pwd)

probe_source="$project_dir/native/probe.c"
android_jni_source="$project_dir/android-app/native/android_jni_probe.c"
android_probe_include="$project_dir/shared/cinterop@androidNative/include"
android_ndk_bin="${ANDROID_NDK_HOME:-}/toolchains/llvm/prebuilt/linux-x86_64/bin"

if [[ -z ${ANDROID_NDK_HOME:-} || ! -d $android_ndk_bin ]]; then
    echo "ANDROID_NDK_HOME must point to the installed Android NDK." >&2
    exit 1
fi

compile_probe_archive() {
    local target=$1 compiler=$2 archiver=$3
    local cinterop_dir="$project_dir/shared/cinterop@$target"
    local output_dir="$build_dir/native/$target"

    mkdir -p "$output_dir"
    "$compiler" -c -I "$cinterop_dir/include" "$probe_source" -o "$output_dir/probe.o"
    "$archiver" rcs "$output_dir/libprobe.a" "$output_dir/probe.o"
    sed "s|@LIBRARY_PATH@|$output_dir|" \
        "$project_dir/templates/probe.def.template" > "$cinterop_dir/probe.def"
}

compile_probe_archive linuxX64 gcc ar
compile_probe_archive linuxArm64 aarch64-linux-gnu-gcc aarch64-linux-gnu-ar
compile_probe_archive mingwX64 x86_64-w64-mingw32-gcc x86_64-w64-mingw32-ar

mkdir -p "$build_dir/native/jvm"
rustc --edition=2021 --crate-type cdylib \
    "$project_dir/native/rust_jni.rs" \
    -o "$build_dir/native/jvm/libsmoke.so"

compile_android_probe() {
    local abi=$1 compiler=$2
    local output_dir="$project_dir/android-app/jniLibs/$abi"

    mkdir -p "$output_dir"
    "$android_ndk_bin/$compiler" -shared -fPIC \
        -I "$android_probe_include" "$android_jni_source" \
        -o "$output_dir/libsmoke.so"
}

compile_android_probe arm64-v8a aarch64-linux-android23-clang
compile_android_probe x86_64 x86_64-linux-android23-clang
compile_android_probe x86 i686-linux-android23-clang

cd "$project_dir"
./kotlin build --build-dir "$toolchain_build_dir"
KMP_RUST_LIB="$build_dir/native/jvm/libsmoke.so" \
    ./kotlin test -m shared -p jvm -p wasmJs --build-dir "$toolchain_build_dir"

shopt -s nullglob
require_one() {
    local label=$1
    shift
    if [[ $# -ne 1 || ! -f $1 ]]; then
        printf 'Expected one %s, found %s.\n' "$label" "$#" >&2
        printf '  %s\n' "$@" >&2
        return 1
    fi
    printf '%s\n' "$1"
}

# These task output locations are pinned by the Kotlin Toolchain wrapper version.
linux_x64="$toolchain_build_dir/tasks/_shared_linkLinuxX64TestDebug/shared_test.kexe"
linux_arm64="$toolchain_build_dir/tasks/_shared_linkLinuxArm64TestDebug/shared_test.kexe"
windows_x64="$toolchain_build_dir/tasks/_shared_linkMingwX64TestDebug/shared_test.exe"
android_native_x64="$toolchain_build_dir/tasks/_shared_linkAndroidNativeX64TestDebug/shared_test.kexe"
android_native_x86="$toolchain_build_dir/tasks/_shared_linkAndroidNativeX86TestDebug/shared_test.kexe"
android_native_arm64="$toolchain_build_dir/tasks/_shared_linkAndroidNativeArm64TestDebug/shared_test.kexe"
android_apk=$(require_one "Android APK" \
    "$toolchain_build_dir"/tasks/_android-app_buildAndroidDebug/*.apk)

install -D "$linux_x64" "$artifact_root/linuxX64/smoke.kexe"
install -D "$linux_arm64" "$artifact_root/linuxArm64/smoke.kexe"
install -D "$windows_x64" "$artifact_root/mingwX64/smoke.exe"
install -D "$android_apk" "$artifact_root/android/smoke.apk"
install -D "$android_native_x64" "$artifact_root/android/smoke-x64.kexe"
install -D "$android_native_x86" "$artifact_root/android/smoke-x86.kexe"
install -D "$android_native_arm64" "$artifact_root/android/smoke-arm64.kexe"
