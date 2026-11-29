// Gradle 8.14 wrapper. AGP 8.10 supports compileSdk 36, which is installed.
plugins {
    id("com.android.application") version "8.10.1" apply false
    // firebase-ai-ondevice pulls kotlin-stdlib 2.4.0, so the compiler must be 2.4.x.
    id("org.jetbrains.kotlin.android") version "2.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0" apply false
}
