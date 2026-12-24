plugins {
    id("com.android.application")
}

// Rebuilt from the installed APK (jadx) on 2026-11-04: the original source was lost.
// No dependencies: framework Views only.
android {
    namespace = "dev.alejandro.tvnotify"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.alejandro.tvnotify"
        minSdk = 21
        targetSdk = 30
        versionCode = 3
        versionName = "1.2.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
