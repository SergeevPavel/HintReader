// Offline tool (run by hand, see scripts/build-dictionary.sh): turns the downloaded dictionary
// sources into the SQLite file bundled with the app. Not part of the app.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

application {
    mainClass.set("com.hintreader.dictbuilder.MainKt")
}

dependencies {
    implementation(project(":dict"))
    implementation(libs.sqlite.jdbc)
    implementation(libs.serialization.json)
}
