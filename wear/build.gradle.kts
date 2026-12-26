plugins {
    alias(libs.plugins.android.application)
}

// 5.0: the Wear OS watch app. It watches for "asleep" with Health Services and tells the phone,
// which goes quiet until the watch says "awake". Same applicationId as the phone app, so the
// two can talk over the Wearable Data Layer and share one Play listing (upload it to the Wear OS track).
android {
    namespace = "com.emtiaj.dndscheduler.wear"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.emtiaj.dndscheduler"
        minSdk = 30
        targetSdk = 35
        // Kept apart from the phone app's numbers (phone 5.0.0 = 8).
        versionCode = 1_000_008
        versionName = "5.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.health.services)
    implementation(libs.play.services.wearable)
}
