plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.khajat.p661nrescue"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.khajat.p661nrescue"
        minSdk = 21
        targetSdk = 34
        versionCode = 131
        versionName = "1.4.10"
    }

    // v1.1.0: keystore debug DIPIN ke file di ~/android-tools
    // (persisten lintas penggantian VM). Keystore bawaan AGP hidup
    // di /root/.android yang TIDAK persisten — keystore lama
    // (sertifikat cc21a5a2…, penanda tangan v0.23–v1.0.1) hilang
    // bersama VM sebelumnya dan tidak bisa dibuat ulang. Mulai
    // v1.1.0 sertifikatnya 108c3f3f… dari keystore pin ini; semua
    // build sesudahnya memakai file yang sama persis.
    signingConfigs {
        create("pinnedDebug") {
            storeFile = file("/home/hatch/android-tools/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            // Build rilis yang diringkas penuh (R8 + shrink resources):
            // permintaan user 24 Nov 2026 — aplikasi harus sangat ringan.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Ditandatangani kunci debug pin (lihat signingConfigs
            // di atas) agar tetap bisa dipasang & ditimpa versi
            // berikutnya tanpa keystore pribadi.
            signingConfig = signingConfigs.getByName("pinnedDebug")
        }
    }
    buildFeatures {
        compose = true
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
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
