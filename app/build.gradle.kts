import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
}

// Firebase settings stay outside this public repository. Without the file the app still builds and works on the TV;
// on a phone it says that delivery over the internet is not configured.
val firebaseFile = File(System.getProperty("user.home"), ".config/notify/google-services.json")
val firebase = if (firebaseFile.exists()) JsonSlurper().parse(firebaseFile) as Map<*, *> else null
val firebaseProject = firebase?.get("project_info") as Map<*, *>?
val firebaseClient = (firebase?.get("client") as List<*>?)?.map { it as Map<*, *> }?.firstOrNull {
    ((it["client_info"] as Map<*, *>)["android_client_info"] as Map<*, *>?)?.get("package_name") == "dev.alejandro.tvnotify"
}
val firebaseKey = (firebaseClient?.get("api_key") as List<*>?)?.first() as Map<*, *>?

// Rebuilt from the installed APK (jadx) on 2026-11-04: the original source was lost.
// Framework Views only; Firebase Messaging, for the phone, is the one library.
android {
    namespace = "dev.alejandro.tvnotify"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.alejandro.tvnotify"
        minSdk = 24
        targetSdk = 36
        versionCode = 4
        versionName = "1.3.0"
        buildConfigField("String", "FCM_PROJECT", "\"${firebaseProject?.get("project_id") ?: ""}\"")
        buildConfigField("String", "FCM_SENDER", "\"${firebaseProject?.get("project_number") ?: ""}\"")
        buildConfigField("String", "FCM_APP_ID", "\"${(firebaseClient?.get("client_info") as Map<*, *>?)?.get("mobilesdk_app_id") ?: ""}\"")
        buildConfigField("String", "FCM_API_KEY", "\"${firebaseKey?.get("current_key") ?: ""}\"")
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("com.google.firebase:firebase-messaging:26.0.3")
    testImplementation("junit:junit:4.13.2")
}
