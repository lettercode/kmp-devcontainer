# Kotlin Multiplatform Devcontainer

Build Kotlin Multiplatform JVM, Android, Wasm, Linux, and Windows targets in one Linux container.
The image includes the JDK, Android SDK and NDK, Node.js, Linux and Windows cross-compilers, Rust for native bindings, and Chromium for browser tests.
The integration fixture uses the Kotlin Toolchain CLI through its checked-in wrapper.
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

On Linux, this direct Docker command uses the image's default `node` UID and GID of `1000`.
Use the Dev Containers extension or CLI with the copied configuration when the host IDs differ, so the workspace bind mount remains writable by `node`.

Run Gradle builds for supported targets with your project's wrapper inside the container.
The integration fixture uses the Kotlin Toolchain and does not install a global Gradle command in the image.

## Targets and CI coverage

The [CI workflow](.github/workflows/ci.yml) builds the image, runs the Kotlin Toolchain fixture inside it, and executes staged artifacts on matching native runners.
For `mingwX64`, CI cross-compiles and stages the artifact in the container, then runs its integration check on a native Windows x64 runner (`windows-2025`).

The fixture is declared with `project.yaml` and per-module `module.yaml` files under `integration-tests/`.
The `shared` module is one Kotlin Multiplatform library containing the common code and target-specific tests.
The only app module is the Android instrumentation host used to run checks on an emulator.
`integration-tests/build.sh` compiles the supporting C and Rust libraries, generates the target cinterop definitions, builds all configured platforms, runs the JVM and Wasm tests, and stages native test executables and the Android APK for CI.
The native tests call C functions through Kotlin/Native cinterop and check their results and pointer widths on Linux, Windows, and Android Native targets.
The JVM test checks Rust JNI, and the Android instrumentation test checks an NDK C JNI probe.
Inside the devcontainer, run `bash build.sh` from `integration-tests/` to build the fixture and stage its artifacts under `integration-tests/build/artifacts/`.
CI runs `bash build.sh /artifacts` to stage the outputs in its shared artifact directory.
The Android Native x86, x64, and ARM64 test executables are staged beside the APK.
Kotlin Toolchain 0.15.0 is pinned by the checked-in wrappers, and Kotlin 2.5.0 is pinned in the shared module template.
The Kotlin Toolchain release owns its Android Gradle Plugin integration version.

| Kotlin target | Where CI builds it | Where CI runs it |
| --- | --- | --- |
| `jvm` | Linux devcontainer | JVM tests in Linux devcontainer (`ubuntu-24.04`) |
| `wasmJs` | Linux devcontainer | Kotlin Toolchain tests in Linux devcontainer (`ubuntu-24.04`) |
| `linuxX64` | Linux devcontainer | Linux x64 (`ubuntu-26.04`) |
| `linuxArm64` | Linux devcontainer | Linux ARM64 (`ubuntu-26.04-arm`) |
| `mingwX64` | Linux devcontainer | Windows x64 (`windows-2025`) |
| `android` | Linux devcontainer | Android 11 (API 30) x86_64 emulator on Linux x64 (`ubuntu-24.04`) |
| `androidNativeX86`, `androidNativeX64` | Kotlin Native and cinterop compilation in Linux devcontainer | Kotlin Native test executable on matching x86/x86_64 ABI of Android 11 (API 30) x86_64 emulator |
| `androidNativeArm64` | Kotlin Native and cinterop compilation in Linux devcontainer | Kotlin Native test executable through the ARM64 executable translator in an Android 15 (API 35) x86_64 Google APIs emulator |

The Kotlin Toolchain does not provide an Android Native application product for this fixture.
CI runs Kotlin Native output directly for Android Native x86 and x64.
CI runs the Android Native ARM64 test executable through the API 35 emulator's ARM64 executable translator and requires the binary to exit successfully with the expected C pointer width.
Kotlin 2.5.0 deprecates the Android Native targets; this fixture continues to compile and run them while the compiler supports them.
Repository CI does not build or test Apple targets.

## Image releases

After the CI smoke jobs pass, pushing a stable Git tag such as `1.2.3` publishes `ghcr.io/lettercode/kmp-devcontainer` with `1.2.3`, `1.2`, `1`, and `latest` tags.
Git tags use the version without a `v` prefix.
The `1` tag tracks the newest 1.x image and is the default image used by `dist/devcontainer.json`.
