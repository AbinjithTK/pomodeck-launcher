import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase config is read from local.properties (git-ignored), never committed.
// Keys: firebase.projectId, firebase.appId, firebase.apiKey, firebase.cloudModel
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun prop(key: String, default: String = "") = "\"" + (localProps.getProperty(key) ?: default) + "\""

android {
    namespace = "com.ajstudio.pomodecklauncher"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ajstudio.pomodecklauncher"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "FB_PROJECT_ID", prop("firebase.projectId"))
        buildConfigField("String", "FB_APP_ID", prop("firebase.appId"))
        buildConfigField("String", "FB_API_KEY", prop("firebase.apiKey"))
        buildConfigField("String", "CLOUD_MODEL", prop("firebase.cloudModel", "gemini-3.5-flash-lite"))
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        jvmToolchain(17)
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")

    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Firebase AI Logic hybrid inference (versions from the Android hybrid get-started guide).
    // The on-device SDK is not in the Firebase BoM yet.
    implementation("com.google.firebase:firebase-ai:18.2.0")
    implementation("com.google.firebase:firebase-ai-ondevice:16.0.0-beta08")
    implementation("com.google.firebase:firebase-appcheck-debug:20.1.0")

    // Pomo's face (the Rive mascot file is res/raw/pomo.riv).
    implementation("app.rive:rive-android:11.17.0")

    // Background agent runs (local only).
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
