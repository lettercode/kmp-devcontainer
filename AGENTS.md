# Repository guidance

## Purpose and layout

This repository builds a reusable Linux development container for Kotlin Multiplatform projects and contains its CI and integration coverage.
The repository root has no Gradle build or wrapper; the standalone `integration-tests/` fixture is a Kotlin Toolchain project.
Its `project.yaml` and `module.yaml` files define the modules and target products, and its checked-in `kotlin` wrappers pin the CLI.
`Dockerfile` builds the image; `dist/devcontainer.json` is the consumer configuration for the published image; documentation lives in `README.md`.
Keep these files and CI coverage in sync.

## Kotlin Toolchain workflow

- Run the fixture from `integration-tests/` so its wrapper finds the adjacent `project.yaml` and module definitions.
  Use `./kotlin --help` and `./kotlin <command> --help` for supported commands and options.
- Keep the Linux and Windows wrappers aligned on the Kotlin Toolchain version and checksum.
  Keep the Kotlin compiler version in `integration-tests/templates/kotlin-version.module-template.yaml` aligned with the intended fixture version.
- `integration-tests/.codex/config.toml` contains local MCP registrations and is intentionally ignored by Git.
  The `klibs` MCP can help with Kotlin library discovery.
- The Compose Hot Reload MCP applies only to a Compose application started with `--compose-hot-reload`.
  The current smoke fixture has no Compose UI, so this MCP is not part of its build or CI coverage.
- When developing a Compose UI in a Kotlin Toolchain project, start the app with `./kotlin run -m <module> --compose-hot-reload`.
  Use MCP `status` as the readiness signal, then use `reload` or `await_reload` after UI edits.
  If startup fails, inspect `lastError` from `status` and use `get_logs` for details.
  Prefer headless mode when it is available.

## Container design

- The base image is Node.js on Debian Trixie, with Eclipse Temurin JDK copied in from the matching Ubuntu Noble image.
  `JAVA_VERSION` and `NODE_VERSION` are Docker build arguments.
- The Kotlin Toolchain CLI is pinned by the checksum-bearing wrappers in `integration-tests/`.
  Kotlin Toolchain version `0.15.0` is pinned in the wrappers, and Kotlin compiler version `2.5.0` is pinned in `integration-tests/templates/kotlin-version.module-template.yaml`.
- The image does not install Gradle globally; the Kotlin Toolchain provisions the build engine it needs for the integration fixture.
- Android command-line tools, platform, build tools, and NDK versions are build arguments in `Dockerfile`.
  The command-line tools archive is pinned by `ANDROID_CMDLINE_TOOLS_SHA256`; update the digest whenever its version or download changes.
- The image installs Rust with rustup (`RUST_TOOLCHAIN`), Linux build tools, and cross-compilers for AArch64 Linux and MinGW x86-64.
  Chromium is provided for browser-based Wasm tests.
- `dist/devcontainer.json` selects the published GHCR image, mounts the consuming project at `/workspace`, shares the host Maven cache, and connects as the non-root `node` user.
  Consumers copy this file and do not need the Dockerfile.

The devcontainer targets are JVM, Android, wasmJs, linuxX64, linuxArm64, mingwX64, androidNativeArm64, androidNativeX64, and androidNativeX86.
Kotlin 2.5.0 deprecates the Android Native targets; keep their CI coverage while the compiler supports them.
The image runs on Linux: targets that need another CPU architecture are cross-compiled in the container, then their outputs must be exercised by CI on an appropriate native runner when that is supported.
Apple targets are excluded from the devcontainer flow because Apple SDKs and C interop require macOS with Xcode.
Apple targets are also excluded from this repository's CI; consumers own Apple builds and tests in their macOS and Xcode workflows.

## CI and integration coverage

CI builds the image and a small Kotlin Multiplatform smoke fixture, rather than relying only on static checks of the Dockerfile.
The `integration-tests/shared/` Kotlin Multiplatform library owns common code, target configuration, and platform tests; `integration-tests/android-app/` is the Android instrumentation host.
`integration-tests/build.sh` compiles the supporting Rust and C libraries, builds all configured targets, runs JVM and Wasm tests, and stages native test executables for native runners.
The JVM tests exercise Rust JNI, and the Linux and Windows native tests exercise C interop and run on matching native runners.
The `mingwX64` test executable is cross-compiled and staged in the container, then run on a native Windows x64 runner.
The Android Native x86 and x64 test executables exercise C interop and run directly on matching emulator ABIs.
The Android Native ARM64 test executable also exercises C interop; CI runs it through the ARM64 executable translator in an API 35 x86_64 emulator and requires its test marker and successful exit.
The integration fixture does not validate consumer Gradle or Kotlin Gradle Plugin configuration, and consumers use their own Gradle wrappers.
Keep host-specific execution on runners matching the output platform.
Make target-to-runner mappings explicit and keep them aligned with the README and workflow matrix.
If an output cannot be run in the available CI environment, say so clearly instead of reporting it as runtime-tested.

Stable SemVer 2 `MAJOR.MINOR.PATCH` tags publish images only after the smoke jobs pass.
Do not prefix Git version tags with `v`.
Keep the semantic image tags and the image tag in `dist/devcontainer.json` aligned.

Keep smoke fixtures small and focused on the tools and targets this container promises.
Because the repository has no root Gradle build, run `bash build.sh [artifactRoot]` from `integration-tests/` for the fixture and run Gradle commands from a consumer project, not from the repository root.
Prefer reproducible version pins in CI; changes to image toolchain versions should be reviewed alongside affected integration coverage.

## Change guidance

- Keep Docker build arguments configurable and avoid silently changing pinned container or Kotlin Toolchain versions.
- When adding a compiler, SDK component, or environment variable, update the README and the integration coverage that proves it is usable.
- Preserve the unprivileged `node` development user and workspace path unless a change has a clear, documented requirement.
- Do not claim a target is supported based only on installed packages.
  Confirm the required compiler invocation and, where applicable, native execution in CI.
- Keep workflows readable: factor out repeated setup only when it makes versioning or target coverage clearer, and use least-privilege workflow permissions.
- For changes, inspect the relevant Docker, Dev Container, YAML, or fixture files.
  Run validation only when requested or when needed to confirm an implementation; do not assume a root Gradle test command exists.
- In `.md` and `.adoc` files, put each sentence on a separate source line while retaining paragraph breaks.
