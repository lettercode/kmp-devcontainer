#!/usr/bin/env bash
# Execute the artifact exactly as received from the Linux build.
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Usage: bash integration-tests/run.sh TARGET ARTIFACT_DIR" >&2
    exit 2
fi
target=$1
cd "$2"

require_machine() {
    if [[ $(uname -s)/$(uname -m) != "$1" ]]; then
        echo "$target requires $1; running on $(uname -s)/$(uname -m)" >&2
        exit 1
    fi
}

require_android_abi() {
    local abi=$1
    local abis
    abis=$(adb shell getprop ro.product.cpu.abilist | tr -d '\r')
    if [[ ,$abis, != *,"$abi",* ]]; then
        echo "The device reports [$abis]; $target requires $abi." >&2
        exit 1
    fi
}

show_android_failure() {
    echo "$1; device crash log:" >&2
    adb logcat -d -b crash -v threadtime || true
    adb logcat -d -b main -b system -v threadtime \
        -s AndroidRuntime:E DEBUG:F libc:F linker:E || true
    if [[ $target == androidNativeArm64 ]]; then
        echo "ARM64 execution bridge:" >&2
        adb shell cat /proc/sys/fs/binfmt_misc/arm64_dyn || true
        adb shell cat /proc/sys/fs/binfmt_misc/arm64_exe || true
        adb shell getprop ro.dalvik.vm.native.bridge || true
    fi
}

run_android() {
    local package=dev.kmpdevcontainer.smoke
    local expected='KMP_SMOKE_OK 64'
    printf 'Running Android instrumentation and C JNI probe for %s\n' "$target"
    adb logcat -c
    adb install smoke.apk
    trap 'adb uninstall dev.kmpdevcontainer.smoke >/dev/null' EXIT
    local report
    report=$(adb shell am instrument -w -r -e native true "$package/smoke.AndroidProbe" | tr -d '\r')
    printf '%s\n' "$report"
    if ! grep -Fxq "INSTRUMENTATION_RESULT: probe=$expected" <<< "$report" \
        || ! grep -Fxq "INSTRUMENTATION_CODE: -1" <<< "$report"; then
        show_android_failure "Android target $target failed"
        return 1
    fi
}

run_android_native() {
    local abi=$1 bits=$2 executable=$3
    local remote="/data/local/tmp/kmp-smoke-$target"
    if [[ $abi != arm64-v8a ]]; then
        require_android_abi "$abi"
    elif ! LC_ALL=C readelf -h "$executable" \
        | grep -Eq '^[[:space:]]*Machine:[[:space:]]+AArch64[[:space:]]*$'; then
        echo "Expected an AArch64 Android Native test executable: $executable" >&2
        return 1
    fi

    printf 'Running Android Native test binary %s on ABI %s\n' "$target" "$abi"
    adb push "$executable" "$remote"
    adb shell chmod 755 "$remote"

    local report
    if ! report=$(adb shell "$remote" 2>&1 | tr -d '\r'); then
        printf '%s\n' "$report" >&2
        show_android_failure "Android Native target $target failed"
        adb shell rm -f "$remote" >/dev/null || true
        return 1
    fi
    printf '%s\n' "$report"
    if ! grep -Fxq "KMP_C_INTEROP_OK $bits" <<< "$report"; then
        show_android_failure "Android Native target $target did not report the expected C pointer width ($bits)"
        adb shell rm -f "$remote" >/dev/null || true
        return 1
    fi
    adb shell rm -f "$remote" >/dev/null
}

case "$target" in
    linuxX64|linuxArm64)
        if [[ $target == linuxX64 ]]; then require_machine Linux/x86_64; else require_machine Linux/aarch64; fi
        # actions/upload-artifact resets file modes on download.
        chmod +x smoke.kexe
        ./smoke.kexe
        ;;
    mingwX64)
        [[ $(uname -s) == MINGW* && $(uname -m) == x86_64 ]] || { echo "Run mingwX64 using Git Bash on Windows x64." >&2; exit 1; }
        ./smoke.exe
        ;;
    android) run_android ;;
    androidNativeArm64) run_android_native arm64-v8a 64 smoke-arm64.kexe ;;
    androidNativeX64) run_android_native x86_64 64 smoke-x64.kexe ;;
    androidNativeX86) run_android_native x86 32 smoke-x86.kexe ;;
    *) echo "Unknown KMP target: $target" >&2; exit 2 ;;
esac
