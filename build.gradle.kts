plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
}

// Keep Gradle build outputs outside the workspace folder so IDE file watchers / Java LSP
// never lock build directories during Windows incremental builds.
val externalBuildRoot = layout.projectDirectory.dir("../.hitas-build")
layout.buildDirectory.set(externalBuildRoot.dir("root"))
subprojects {
    layout.buildDirectory.set(externalBuildRoot.dir(name))
}
