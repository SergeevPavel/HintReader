plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// All checks that need no device, in one command (docs/DEVICE_TESTING.md → The loop).
tasks.register("checkAll") {
    group = "verification"
    description = "JVM tests of :fb2, :epub, :dict, :ai, :catalog and :app, and the app's lint."
    dependsOn(":fb2:test", ":epub:test", ":dict:test", ":ai:test", ":catalog:test", ":app:testDebugUnitTest", ":app:lintDebug")
}
