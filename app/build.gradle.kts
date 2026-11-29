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
        versionCode = 7
        versionName = "0.6.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release APK is built unsigned and signed by scripts/sign-release.sh with the key kept
    // outside the repo (key rotation, which the Gradle plugin cannot do; see docs/RELEASE.md).

    buildTypes {
        // Development app "HintReader Dev" (M2, PM 2026-11-22): installs next to the PM's
        // HintReader with its own library; may drop its database (see AppDatabase).
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        // Run the :fb2 JVM test suite on the device too, against Android's built-in XmlPullParser.
        // App JVM unit tests reuse the parser fixtures.
        getByName("test") {
            resources.directories.add("../fb2/src/test/resources")
        }
        getByName("androidTest") {
            kotlin.directories.add("../fb2/src/test/kotlin")
            // :dict logic tests on Android's regex engine (its JDBC tests stay on the JVM).
            kotlin.directories.add("../dict/src/test/kotlin")
            resources.directories.add("../fb2/src/test/resources")
        }
    }
}

dependencies {
    implementation(project(":fb2"))
    implementation(project(":dict"))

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
