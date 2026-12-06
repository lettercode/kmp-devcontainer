# Repository guidance

## Purpose and layout

This repository builds a reusable Linux development container for Kotlin Multiplatform projects and contains its CI and integration coverage.
The repository root has no Gradle build or wrapper; the standalone `integration-tests/` fixture has a Gradle Kotlin Script build.
`Dockerfile` builds the image; `dist/devcontainer.json` is the consumer configuration for the published image; documentation lives in `README.md`.
Keep these files and CI coverage in sync.

## Container design

- The base image is Node.js on Debian Trixie, with Eclipse Temurin JDK copied in from the matching Ubuntu Noble image.
  `JAVA_VERSION` and `NODE_VERSION` are Docker build arguments.
- Gradle 9.7.0 is installed for the `integration-tests/` Kotlin Multiplatform build.
  `GRADLE_VERSION` and `GRADLE_SHA256` are configurable Docker build arguments.
- Android command-line tools, platform, build tools, and NDK versions are build arguments in `Dockerfile`.
  The command-line tools archive is pinned by `ANDROID_CMDLINE_TOOLS_SHA256`; update the digest whenever its version or download changes.
- The image installs Rust with rustup (`RUST_TOOLCHAIN`), Linux build tools, and cross-compilers for AArch64 Linux and MinGW x86-64.
  Chromium is provided for browser-based Wasm tests.
- `dist/devcontainer.json` selects the published GHCR image, mounts the consuming project at `/workspace`, shares the host Maven cache, and connects as the non-root `node` user.
  Consumers copy this file and do not need the Dockerfile.

The devcontainer targets are JVM, Android, wasmJs, linuxX64, linuxArm64, mingwX64, androidNativeArm64, androidNativeX64, and androidNativeX86.
The image runs on Linux: targets that need another CPU architecture are cross-compiled in the container, then their outputs must be exercised by CI on an appropriate native runner when that is supported.
Apple targets are excluded from the devcontainer flow because Apple SDKs and C interop require macOS with Xcode.
Build and test Apple targets in a separate native macOS CI job, and distinguish target compilation, framework linking, and runtime test coverage.
Be precise about which stages compile and which stages execute; a successful cross-compile alone is not a native runtime check.

## CI and integration coverage

CI builds the image and a small Kotlin Multiplatform smoke fixture, rather than relying only on static checks of the Dockerfile.
The standard `org.jetbrains.kotlin.multiplatform` plugin configures targets and source sets in `integration-tests/shared/`; Android instrumentation is hosted by the separate `integration-tests/android-app/` application module.
The Linux fixture exercises Rust JNI and C interop and executes artifacts on suitable runners.
The `mingwX64` artifact is cross-compiled and staged in the container and run on a native Windows x64 runner.
The standalone Apple fixture builds all supported Apple targets, calls a C interop function from its tests, and runs on macOS and available Apple simulators.
It does not validate Gradle or Kotlin Gradle Plugin compatibility for consuming projects, which use their own Gradle wrappers.
Keep host-specific execution on runners matching the output platform.
Make target-to-runner mappings explicit and keep them aligned with the README and workflow matrix.
If an output cannot be run in the available CI environment, say so clearly instead of reporting it as runtime-tested.

Stable SemVer 2 `MAJOR.MINOR.PATCH` tags publish images only after the smoke jobs pass.
Do not prefix Git version tags with `v`.
Keep the semantic image tags and the image tag in `dist/devcontainer.json` aligned.

Keep smoke fixtures small and focused on the tools and targets this container promises.
Because the repository has no root Gradle build, run Gradle commands from `integration-tests/` or a consumer project, not from the repository root.
Prefer reproducible version pins in CI; changes to image toolchain versions should be reviewed alongside affected integration coverage.

## Change guidance

- Keep Docker build arguments configurable and avoid silently changing pinned toolchain versions.
- When adding a compiler, SDK component, or environment variable, update the README and the integration coverage that proves it is usable.
- Preserve the unprivileged `node` development user and workspace path unless a change has a clear, documented requirement.
- Do not claim a target is supported based only on installed packages.
  Confirm the required compiler invocation and, where applicable, native execution in CI.
- Keep workflows readable: factor out repeated setup only when it makes versioning or target coverage clearer, and use least-privilege workflow permissions.
- For changes, inspect the relevant Docker, Dev Container, YAML, or fixture files.
  Run validation only when requested or when needed to confirm an implementation; do not assume a root Gradle test command exists.
- In `.md` and `.adoc` files, put each sentence on a separate source line while retaining paragraph breaks.
