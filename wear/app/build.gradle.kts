plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.remote.wear"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.remote.app"  // MUSS GLEICH sein wie Phone!
        // WearOS minimum SDK
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // ====== WEAROS BASIS ======
    implementation("androidx.wear:wear:1.3.0")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-ktx:1.8.2")

    // ====== HEALTH SERVICES (für echte Herzfrequenz!) ======
    implementation("androidx.health:health-services-client:1.0.0-rc02")

    // ====== WEARABLE DATA LAYER (Watch <-> Phone Kommunikation) ======
    implementation("com.google.android.gms:play-services-wearable:18.1.0")

    // ====== COROUTINES (für async Operationen) ======
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.7.3")
    
    // ====== GUAVA (für ListenableFuture) ======
    implementation("com.google.guava:guava:32.1.3-android")
}
