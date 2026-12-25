import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.hintreader.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.hintreader.app"
        minSdk = 26 // API 26+: justified text (StaticLayout) and modern SAF behaviour
        targetSdk = 37
        versionCode = 12
        versionName = "0.8.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release key, kept outside the repo in ~/.hintreader (docs/RELEASE.md → Signing).
    // Without it, release builds are unsigned and cannot be installed.
    val signing = File(System.getProperty("user.home"), ".hintreader/release.properties")
    if (signing.exists()) {
        val props = Properties().apply { signing.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = File(signing.parentFile, props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    }

    buildTypes {
        // Development app "HintReader Dev": installs next to the PM's HintReader with its own
        // library; may drop its database (see AppDatabase and docs/RELEASE.md → Two apps).
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        // Run the :fb2 and :epub JVM test suites on the device too, against Android's built-in XmlPullParser.
        // App JVM unit tests reuse the parser fixtures and the EPUB builder.
        getByName("test") {
            resources.directories.add("../fb2/src/test/resources")
            kotlin.directories.add("../epub/src/test/kotlin")
        }
        getByName("androidTest") {
            // Exported Room schemas, for migration tests (MigrationTestHelper).
            assets.directories.add("$projectDir/schemas")
            kotlin.directories.add("../fb2/src/test/kotlin")
            kotlin.directories.add("../epub/src/test/kotlin")
            // :dict logic tests on Android's regex engine (its JDBC tests stay on the JVM).
            kotlin.directories.add("../dict/src/test/kotlin")
            resources.directories.add("../fb2/src/test/resources")
        }
    }
}

dependencies {
    implementation(project(":book"))
    implementation(project(":fb2"))
    implementation(project(":epub"))
    implementation(project(":dict"))
    implementation(project(":ai"))
    implementation(project(":catalog"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coroutines.android)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kxml2)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

ksp {
    // Schema history for release migrations (docs/RELEASE.md): commit app/schemas/.
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}
