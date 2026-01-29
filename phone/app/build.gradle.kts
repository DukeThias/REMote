plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.remote.phone"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.remote.app"  // MUSS GLEICH sein wie Watch!
        minSdk = 26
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
    // ====== ANDROID BASIS ======
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")

    // ====== WEARABLE DATA LAYER (Watch <-> Phone) ======
    implementation("com.google.android.gms:play-services-wearable:18.1.0")
}
