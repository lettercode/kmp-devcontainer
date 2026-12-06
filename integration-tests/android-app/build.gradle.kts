import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.Sync

plugins {
    alias(libs.plugins.android.application)
}

abstract class StageAndroidNativeLibraries : Sync() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty
}

android {
    namespace = "dev.kmpdevcontainer.smoke"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.kmpdevcontainer.smoke"
        minSdk = 23
        targetSdk = 37
    }

}

dependencies {
    implementation(project(":shared"))
}

val artifactRoot = rootProject.providers.gradleProperty("artifactRoot")
    .map { rootProject.file(it) }
    .orElse(rootProject.layout.buildDirectory.dir("artifacts").get().asFile)
    .get()
val androidArtifactTargets = listOf(
    "android",
    "androidNativeArm64",
    "androidNativeX64",
    "androidNativeX86",
)
val stageAndroidNativeLibraries = tasks.register<StageAndroidNativeLibraries>("stageAndroidNativeLibraries") {
    dependsOn(":shared:stageAndroidNativeLibraries")
    from(project(":shared").layout.buildDirectory.dir("generated/jniLibs"))
    into(outputDirectory)
}

tasks.named("preBuild") {
    dependsOn(stageAndroidNativeLibraries)
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            stageAndroidNativeLibraries,
            StageAndroidNativeLibraries::outputDirectory,
        )
    }
}

val stageAndroidTasks = androidArtifactTargets.map { target ->
    val taskName = "stage" + target.replaceFirstChar { it.uppercase() } + "Artifact"
    tasks.register<Sync>(taskName) {
        group = "build"
        description = "Stage the Android smoke APK for $target."
        dependsOn("assembleDebug")
        from(layout.buildDirectory.dir("outputs/apk/debug")) {
            include("*.apk")
            rename { "smoke.apk" }
        }
        into(artifactRoot.resolve(target))
    }
}

tasks.register("stageAndroidArtifacts") {
    group = "build"
    description = "Stage the Android APK for the Android and Android Native smoke targets."
    dependsOn(stageAndroidTasks)
}
