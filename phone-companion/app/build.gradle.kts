plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "com.example.slideremote"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.slideremote"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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
    // Garmin Connect IQ Mobile SDK, published on Maven Central.
    implementation("com.garmin.connectiq:ciq-companion-app-sdk:2.4.0@aar")
}
