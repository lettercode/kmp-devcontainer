# Kotlin Multiplatform Devcontainer

Build Kotlin Multiplatform JVM, Android, Wasm, Linux, and Windows targets in one Linux container.
The image includes the JDK, Gradle 9.7.0, Android SDK and NDK, Node.js, Linux and Windows cross-compilers, Rust for native bindings, and Chromium for browser tests.
Apple targets are outside this Linux devcontainer and require macOS with Xcode.

## Use in your project

Copy [dist/devcontainer.json](dist/devcontainer.json) to `.devcontainer/devcontainer.json` at the root of your project.
For VS Code, start Docker and install the Dev Containers extension.
Make sure the host's `~/.m2` directory exists for the shared local Maven cache.
Open the project and choose **Dev Containers: Reopen in Container**.

To use the image from Docker without VS Code, run this from your project root.

```sh
docker run --rm -it -v "$PWD:/workspace" -w /workspace ghcr.io/lettercode/kmp-devcontainer:1 bash
```

Run Gradle builds for supported targets with your project's wrapper inside the container.

## Targets and CI coverage

The [CI workflow](.github/workflows/ci.yml) builds the image, runs the Linux, Android, and Wasm integration fixture inside it, and executes staged artifacts on matching native runners.
For `mingwX64`, CI cross-compiles and stages the artifact in the container, then runs its integration test on a native Windows x64 runner (`windows-2025`).

The Linux integration fixture uses the standard Kotlin Multiplatform Gradle plugin and conventional `commonMain`, `jvmMain`, `nativeMain`, and `wasmJsMain` source sets.
The shared library lives in `integration-tests/shared/`, and the Android instrumentation APK is a separate `integration-tests/android-app/` module.
Inside the devcontainer, run `gradle build` from `integration-tests/` to build its Linux-compatible targets and stage artifacts.
CI uses `gradle build -PartifactRoot=/artifacts` to place artifacts in its shared directory.
Kotlin 2.4.21 and Android Gradle Plugin 9.3.1 are pinned in the version catalog.

| Kotlin target | Where CI builds it | Where CI runs it |
| --- | --- | --- |
| `jvm` | Linux devcontainer | Linux x64 (`ubuntu-26.04`) |
| `wasmJs` | Linux devcontainer | Node.js in the Linux devcontainer (`ubuntu-24.04`) |
| `linuxX64` | Linux devcontainer | Linux x64 (`ubuntu-26.04`) |
| `linuxArm64` | Linux devcontainer | Linux ARM64 (`ubuntu-26.04-arm`) |
| `mingwX64` | Linux devcontainer | Windows x64 (`windows-2025`) |
| `android` | Linux devcontainer | Android 11 (API 30) x86_64 emulator on Linux x64 (`ubuntu-24.04`) |
| `androidNativeX86`, `androidNativeX64` | Linux devcontainer | Android 11 (API 30) x86_64 emulator with native x86/x86_64 execution |
| `androidNativeArm64` | Linux devcontainer | Android 11 (API 30) x86_64 emulator using ARM64 ABI translation |

Repository CI does not build or test Apple targets.

## Image releases

After the CI smoke jobs pass, pushing a stable Git tag such as `1.2.3` publishes `ghcr.io/lettercode/kmp-devcontainer` with `1.2.3`, `1.2`, `1`, and `latest` tags.
Git tags use the version without a `v` prefix.
The `1` tag tracks the newest 1.x image and is the default image used by `dist/devcontainer.json`.
