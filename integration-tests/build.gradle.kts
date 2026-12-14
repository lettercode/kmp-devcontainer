plugins {
    base
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.android.application) apply false
}

tasks.register("stageSmokeArtifacts") {
    group = "verification"
    description = "Build the KMP targets and stage artifacts for the native CI runners."
    dependsOn(
        ":shared:stageJvmArtifact",
        ":shared:stageNativeArtifacts",
        ":shared:wasmJsNodeDevelopmentRun",
        ":android-app:stageAndroidArtifacts",
    )
}

tasks.named("build") {
    dependsOn("stageSmokeArtifacts")
}
