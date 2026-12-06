import java.io.File
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Jar
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
}

enum class NativeOutputKind {
    EXECUTABLE,
    ANDROID_SHARED_LIBRARY,
}

data class NativeTargetSpec(
    val target: KotlinNativeTarget,
    val name: String,
    val cCompiler: String,
    val outputKind: NativeOutputKind,
    val androidAbi: String? = null,
)

val nativeTargets = mutableListOf<NativeTargetSpec>()

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    android {
        namespace = "dev.kmpdevcontainer.shared"
        compileSdk = 37
        minSdk = 23
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        nodejs()
        binaries.executable()
    }

    nativeTargets += NativeTargetSpec(linuxX64(), "linuxX64", "gcc", NativeOutputKind.EXECUTABLE)
    nativeTargets += NativeTargetSpec(linuxArm64(), "linuxArm64", "aarch64-linux-gnu-gcc", NativeOutputKind.EXECUTABLE)
    nativeTargets += NativeTargetSpec(mingwX64(), "mingwX64", "x86_64-w64-mingw32-gcc", NativeOutputKind.EXECUTABLE)

    val ndkBin = File(
        System.getenv("ANDROID_NDK_HOME") ?: error("ANDROID_NDK_HOME is required for Android Native targets"),
        "toolchains/llvm/prebuilt/linux-x86_64/bin",
    )
    nativeTargets += NativeTargetSpec(
        androidNativeArm64(), "androidNativeArm64", File(ndkBin, "aarch64-linux-android23-clang").absolutePath,
        NativeOutputKind.ANDROID_SHARED_LIBRARY, "arm64-v8a",
    )
    nativeTargets += NativeTargetSpec(
        androidNativeX64(), "androidNativeX64", File(ndkBin, "x86_64-linux-android23-clang").absolutePath,
        NativeOutputKind.ANDROID_SHARED_LIBRARY, "x86_64",
    )
    nativeTargets += NativeTargetSpec(
        androidNativeX86(), "androidNativeX86", File(ndkBin, "i686-linux-android23-clang").absolutePath,
        NativeOutputKind.ANDROID_SHARED_LIBRARY, "x86",
    )
}

val artifactRoot = rootProject.providers.gradleProperty("artifactRoot")
    .map { rootProject.file(it) }
    .orElse(rootProject.layout.buildDirectory.dir("artifacts").get().asFile)
    .get()
val interopDirectory = layout.projectDirectory.dir("src/nativeInterop/cinterop")
val probeDefinition = interopDirectory.file("probe.def").asFile
val probeSource = interopDirectory.file("probe.c").asFile
val probeIncludeDirectory = interopDirectory.dir("include").asFile
val linuxArtifactTasks = mutableListOf<String>()
val androidNativeLinkTasks = mutableListOf<TaskProvider<*>>()
val androidNativeLibraries = linkedMapOf<String, File>()

nativeTargets.forEach { spec ->
    val taskSuffix = spec.name.replaceFirstChar { it.uppercase() }
    val probeObject = layout.buildDirectory.file("interop/${spec.name}/probe.o")
    val compileProbe = tasks.register<Exec>("compileProbe$taskSuffix") {
        inputs.files(probeSource, probeDefinition, fileTree(probeIncludeDirectory))
        outputs.file(probeObject)
        doFirst {
            probeObject.get().asFile.parentFile.mkdirs()
        }
        commandLine(
            spec.cCompiler,
            "-c",
            "-fPIC",
            "-I${probeIncludeDirectory.absolutePath}",
            probeSource.absolutePath,
            "-o",
            probeObject.get().asFile.absolutePath,
        )
    }

    spec.target.compilations.getByName("main").cinterops.create("probe") {
        definitionFile.set(probeDefinition)
        compilerOpts("-I${probeIncludeDirectory.absolutePath}")
    }

    when (spec.outputKind) {
        NativeOutputKind.EXECUTABLE -> {
            spec.target.binaries.executable(listOf(NativeBuildType.DEBUG)) {
                baseName = "smoke"
                linkerOpts.add(probeObject.get().asFile.absolutePath)
                linkTaskProvider.configure { dependsOn(compileProbe) }
            }
            val executable = spec.target.binaries.getExecutable(NativeBuildType.DEBUG)
            val stageTaskName = "stage${taskSuffix}Artifact"
            tasks.register<Sync>(stageTaskName) {
                dependsOn(executable.linkTaskProvider)
                from(executable.outputFile)
                into(artifactRoot.resolve(spec.name))
            }
            linuxArtifactTasks += stageTaskName
        }

        NativeOutputKind.ANDROID_SHARED_LIBRARY -> {
            spec.target.binaries.sharedLib(listOf(NativeBuildType.DEBUG)) {
                baseName = "smoke"
                linkerOpts.add(probeObject.get().asFile.absolutePath)
                linkTaskProvider.configure { dependsOn(compileProbe) }
            }
            val sharedLibrary = spec.target.binaries.getSharedLib(NativeBuildType.DEBUG)
            androidNativeLinkTasks += sharedLibrary.linkTaskProvider
            androidNativeLibraries[requireNotNull(spec.androidAbi)] = sharedLibrary.outputFile
        }
    }
}

tasks.register("stageNativeArtifacts") {
    group = "build"
    description = "Stage Kotlin/Native executables for their matching CI runners."
    dependsOn(linuxArtifactTasks)
}

tasks.register<Sync>("stageAndroidNativeLibraries") {
    group = "build"
    description = "Stage Android Native shared libraries for the Android smoke app."
    dependsOn(androidNativeLinkTasks)
    androidNativeLibraries.forEach { (abi, library) ->
        from(library) {
            into(abi)
        }
    }
    into(layout.buildDirectory.dir("generated/jniLibs"))
}

val jvmCompilation = extensions
    .getByType<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension>()
    .targets.getByName("jvm")
    .compilations.getByName("main")
val jvmRuntimeClasspath = configurations.named("jvmRuntimeClasspath")
val jvmSmokeJar = tasks.register<Jar>("jvmSmokeJar") {
    dependsOn(jvmCompilation.compileTaskProvider)
    from(jvmCompilation.output)
    from({
        jvmRuntimeClasspath.get().files.map { dependency ->
            if (dependency.isDirectory) dependency else zipTree(dependency)
        }
    })
    archiveFileName.set("smoke.jar")
    destinationDirectory.set(layout.buildDirectory.dir("smoke/jvm"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest.attributes["Main-Class"] = "smoke.MainKt"
}

val rustSource = layout.projectDirectory.file("src/jvmMain/rust/lib.rs")
val rustLibrary = layout.buildDirectory.file("smoke/jvm/libsmoke.so")
val compileRustJni = tasks.register<Exec>("compileRustJni") {
    inputs.file(rustSource)
    outputs.file(rustLibrary)
    doFirst {
        rustLibrary.get().asFile.parentFile.mkdirs()
    }
    commandLine(
        "rustc", "--edition=2021", "--crate-type", "cdylib",
        rustSource.asFile.absolutePath, "-o", rustLibrary.get().asFile.absolutePath,
    )
}

tasks.register<Sync>("stageJvmArtifact") {
    group = "build"
    description = "Stage the JVM smoke JAR and its Rust JNI library."
    dependsOn(jvmSmokeJar, compileRustJni)
    from(jvmSmokeJar.flatMap { it.archiveFile })
    from(rustLibrary)
    into(artifactRoot.resolve("jvm"))
}

plugins.withType<org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec>().download.set(false)
}

tasks.named("wasmJsNodeDevelopmentRun") {
    dependsOn("wasmJsProductionExecutableCompileSync")
}
