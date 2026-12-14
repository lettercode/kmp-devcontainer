import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val interopDirectory = layout.projectDirectory.dir("src/nativeInterop/cinterop")
val probeDefinition = interopDirectory.file("apple_probe.def").asFile
val probeIncludeDirectory = interopDirectory.dir("include").asFile

kotlin {
    val appleTargets: List<KotlinNativeTarget> = listOf(
        macosArm64(),
        iosArm64(),
        iosSimulatorArm64(),
        iosX64(),
        watchosArm64(),
        watchosDeviceArm64(),
        watchosSimulatorArm64(),
        tvosArm64(),
        tvosSimulatorArm64(),
    )

    appleTargets.forEach { target ->
        target.compilations.getByName("main").cinterops.create("appleProbe") {
            definitionFile.set(probeDefinition)
            compilerOpts("-I${probeIncludeDirectory.absolutePath}")
        }

        target.binaries.framework {
            baseName = "AppleTargetsSmoke"
        }
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.register("appleTargetsSmoke") {
    group = "verification"
    description = "Build Apple frameworks with C interop and run tests on macOS and Apple simulators."
    dependsOn(
        "linkDebugFrameworkMacosArm64",
        "linkDebugFrameworkIosArm64",
        "linkDebugFrameworkIosSimulatorArm64",
        "linkDebugFrameworkIosX64",
        "linkDebugFrameworkWatchosArm64",
        "linkDebugFrameworkWatchosDeviceArm64",
        "linkDebugFrameworkWatchosSimulatorArm64",
        "linkDebugFrameworkTvosArm64",
        "linkDebugFrameworkTvosSimulatorArm64",
        "compileTestKotlinIosArm64",
        "compileTestKotlinIosX64",
        "compileTestKotlinWatchosArm64",
        "compileTestKotlinWatchosDeviceArm64",
        "compileTestKotlinTvosArm64",
        "macosArm64Test",
        "iosSimulatorArm64Test",
        "watchosSimulatorArm64Test",
        "tvosSimulatorArm64Test",
    )
}
