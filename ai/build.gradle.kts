// Client for AI models behind the OpenAI-style chat-completions API. Pure Kotlin/JVM: tested
// on the JVM against a local HTTP server.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

dependencies {
    // Only the JSON tree API (no compiler plugin, no generated serializers).
    implementation(libs.serialization.json)
    testImplementation(libs.junit)
}
