plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    // Tests that read the real dictionary file through JDBC: JVM only (the logic tests in
    // src/test also run on the device, compiled into the app's androidTest). Must be the
    // Kotlin source set: a directory added to Gradle's `sourceSets.test` is not compiled.
    sourceSets.getByName("test").kotlin.srcDir("src/test-jdbc/kotlin")
}

dependencies {
    testImplementation(libs.junit)
    // Tests against the real dictionary file read it through JDBC (the app uses Android's SQLite).
    testImplementation(libs.sqlite.jdbc)
}
