# Kotlin Multiplatform Devcontainer

Build Kotlin Multiplatform JVM, Android, Wasm, Linux, and Windows targets in one Linux container.
The image includes the JDK, Gradle 9.7.0, Android SDK and NDK, Node.js, Linux and Windows cross-compilers, Rust for native bindings, and Chromium for browser tests.
Apple targets are built and tested on macOS with Xcode because Apple SDKs and native C interop are outside the Linux devcontainer flow.

## Use in your project

Copy [dist/devcontainer.json](dist/devcontainer.json) to `.devcontainer/devcontainer.json` at the root of your project.
For VS Code, start Docker and install the Dev Containers extension.
Make sure the host's `~/.m2` directory exists for the shared local Maven cache.
Open the project and choose **Dev Containers: Reopen in Container**.

To use the image from Docker without VS Code, run this from your project root.

```sh
docker run --rm -it -v "$PWD:/workspace" -w /workspace ghcr.io/lettercode/kmp-devcontainer:1 bash
```

Run Linux-compatible Gradle builds with your project's wrapper inside the container.
Run Apple Gradle or Kotlin Toolchain builds on macOS with Xcode selected and initialized.

## Targets and CI coverage

The [CI workflow](.github/workflows/ci.yml) builds the image and then runs the Linux, Android, and Wasm integration fixture inside it.
The Linux integration build has no Apple targets or Apple build tasks.
A standalone [Apple smoke fixture](integration-tests/apple-smoke/) builds all nine supported Apple targets on a native Apple Silicon macOS runner with Xcode.
Each Apple target configures C interop, links a framework, and compiles the test call to a C function.
CI runs the C interop test on macOS and the ARM64 iOS, watchOS, and tvOS simulators.
CI links device-target frameworks and compiles their tests, but does not claim runtime coverage for physical devices or the `iosX64` simulator.
Other artifacts run on their matching native runner or Android emulator.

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

### Apple build boundary

| Apple targets | Linux devcontainer | Native macOS CI |
| --- | --- | --- |
| `macosArm64` | Excluded | C interop framework link and macOS test execution |
| `iosArm64`, `iosSimulatorArm64`, `iosX64` | Excluded | C interop framework links for all three targets and test execution on `iosSimulatorArm64` |
| `watchosArm64`, `watchosDeviceArm64`, `watchosSimulatorArm64` | Excluded | C interop framework links for all three targets and test execution on `watchosSimulatorArm64` |
| `tvosArm64`, `tvosSimulatorArm64` | Excluded | C interop framework links for both targets and test execution on `tvosSimulatorArm64` |

The Apple smoke test calls an inline C function through Kotlin/Native's generated C bindings.
Apple device targets are linked and their test code is compiled, while runtime tests run on macOS and available ARM64 simulators.
Kotlin/Native's [target and host support](https://kotlinlang.org/docs/native-target-support.html) requires a macOS host with Xcode and Apple SDKs for Apple target interop, final linking, and tests.
The fixture covers all currently supported macOS, iOS, watchOS, and tvOS targets.
VisionOS is not a Kotlin/Native target, and deprecated targets such as `macosX64`, `tvosX64`, `watchosX64`, and `watchosArm32` are excluded.

### Build Apple targets with Kotlin Gradle

Use a macOS host with Xcode installed, selected, and initialized before building Apple targets.
Select and initialize Xcode from the project shell with:

```sh
sudo xcode-select --switch /Applications/Xcode.app/Contents/Developer
sudo xcodebuild -license accept
xcodebuild -runFirstLaunch
```

For simulator test tasks, install the corresponding iOS, watchOS, and tvOS simulator runtimes in Xcode.
In the repository, run the native Apple smoke fixture from its standalone build directory.

```sh
cd integration-tests/apple-smoke
gradle --no-daemon appleTargetsSmoke
```

For a consuming Kotlin Gradle project, declare the Apple targets and the binaries your project needs in its `kotlin {}` block.
Put C headers and `.def` files in `src/nativeInterop/cinterop/` and configure the cinterop for each Apple target's `main` compilation.
Use the same definition on the Apple targets and enable `kotlin.mpp.enableCInteropCommonization=true` when shared Apple source sets consume the commonized bindings.
Run target compilation and framework-link tasks on macOS, then run simulator test tasks for runtime coverage.

```sh
./gradlew :shared:linkDebugFrameworkIosArm64
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64 :shared:iosSimulatorArm64Test
```

Physical-device targets can be compiled and linked from macOS, but running their tests requires attached or hosted Apple devices.
For framework task names and cinterop setup, see the [Kotlin Multiplatform compilation guide](https://kotlinlang.org/docs/multiplatform/multiplatform-configure-compilations.html) and [C interop guide](https://kotlinlang.org/docs/native-c-interop.html).

### Build Apple targets with Kotlin Toolchain

Run Kotlin Toolchain commands on macOS with Xcode installed and initialized.
In a `kmp/lib` module, declare the Apple targets explicitly in `product.platforms`.

```yaml
product:
  type: kmp/lib
  platforms: [macosArm64, iosArm64, iosSimulatorArm64, iosX64, watchosArm64, watchosDeviceArm64, watchosSimulatorArm64, tvosArm64, tvosSimulatorArm64]
```

Put C interop `.def` files in the module-root `cinterop/` directory and vendored headers in its `include/` directory.
Kotlin Toolchain detects these files and configures cinterop for applicable native targets.
Build the Apple library targets and run tests on macOS and simulator targets with:

```sh
./kotlin build -m shared \
  -p macosArm64 -p iosArm64 -p iosSimulatorArm64 -p iosX64 \
  -p watchosArm64 -p watchosDeviceArm64 -p watchosSimulatorArm64 \
  -p tvosArm64 -p tvosSimulatorArm64
./kotlin test -m shared -p macosArm64 -p iosSimulatorArm64 \
  -p watchosSimulatorArm64 -p tvosSimulatorArm64
```

The build produces Kotlin/Native library variants, not Xcode app bundles or Gradle framework binaries.
The test command runs only where a macOS or simulator test runner is available.
The [Kotlin Toolchain multiplatform guide](https://kotlin-toolchain.org/latest/user-guide/multiplatform/), [native interop guide](https://kotlin-toolchain.org/latest/user-guide/advanced/native-interop/), and [testing guide](https://kotlin-toolchain.org/latest/user-guide/testing/) describe target, cinterop, and test configuration.

## Image releases

After the CI smoke jobs pass, pushing a stable Git tag such as `1.2.3` publishes `ghcr.io/lettercode/kmp-devcontainer` with `1.2.3`, `1.2`, `1`, and `latest` tags.
Git tags use the version without a `v` prefix.
The `1` tag tracks the newest 1.x image and is the default image used by `dist/devcontainer.json`.
