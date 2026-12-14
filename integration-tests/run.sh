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

expected=KMP_SMOKE_OK
run_android() {
    local abi=${1:-} bits=${2:-}
    local package=dev.kmpdevcontainer.smoke
    local install_args=() instrument_args=()
    printf 'Running Android target %s on ABI %s\n' "$target" "${abi:-device default}"
    if [[ -n $abi ]]; then
        local abis
        abis=$(adb shell getprop ro.product.cpu.abilist | tr -d '\r')
        if [[ ,$abis, != *,"$abi",* ]]; then
            echo "The device reports [$abis]; $target requires $abi." >&2
            exit 1
        fi
        install_args=(--abi "$abi")
        instrument_args=(-e native true)
        expected+=" $bits"
    fi
    adb logcat -c
    adb install "${install_args[@]}" smoke.apk
    trap 'adb uninstall dev.kmpdevcontainer.smoke >/dev/null' EXIT
    local report
    report=$(adb shell am instrument -w -r "${instrument_args[@]}" "$package/smoke.AndroidProbe" | tr -d '\r')
    printf '%s\n' "$report"
    if ! grep -Fxq "INSTRUMENTATION_RESULT: probe=$expected" <<< "$report" \
        || ! grep -Fxq "INSTRUMENTATION_CODE: -1" <<< "$report"; then
        echo "Android target $target failed; device crash log:" >&2
        adb logcat -d -b crash -v threadtime || true
        adb logcat -d -b main -b system -v threadtime \
            -s AndroidRuntime:E DEBUG:F libc:F linker:E || true
        return 1
    fi
}

case "$target" in
    jvm)
        require_machine Linux/x86_64
        actual=$(java -Djava.library.path=. -jar smoke.jar)
        ;;
    linuxX64|linuxArm64)
        if [[ $target == linuxX64 ]]; then require_machine Linux/x86_64; else require_machine Linux/aarch64; fi
        # actions/upload-artifact resets file modes on download.
        chmod +x smoke.kexe
        actual=$(./smoke.kexe)
        expected+=" 64"
        ;;
    mingwX64)
        [[ $(uname -s) == MINGW* && $(uname -m) == x86_64 ]] || { echo "Run mingwX64 using Git Bash on Windows x64." >&2; exit 1; }
        actual=$(./smoke.exe | tr -d '\r')
        expected+=" 64"
        ;;
    android) run_android; exit ;;
    androidNativeArm64) run_android arm64-v8a 64; exit ;;
    androidNativeX64) run_android x86_64 64; exit ;;
    androidNativeX86) run_android x86 32; exit ;;
    *) echo "Unknown KMP target: $target" >&2; exit 2 ;;
esac

printf '%s\n' "$actual"
if [[ $actual != "$expected" ]]; then
    echo "Expected '$expected' from $target." >&2
    exit 1
fi
