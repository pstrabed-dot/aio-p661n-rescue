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
        versionCode = 135
        versionName = "1.4.14"
    }

    // Signing (portable): pass your own keystore with
    //   -PaioKeystore=/path/keystore.jks  (or env AIO_KEYSTORE)
    //   -PaioKeystorePassword=... -PaioKeyAlias=... -PaioKeyPassword=...
    // Without one, release builds fall back to the standard debug key.
    // The official releases are signed with the maintainer's pinned
    // keystore (certificate SHA-256 108c3f3f..., since v1.1.0); that
    // keystore is NOT in this repository, so a self-built APK has a
    // different signature and cannot update over an official install.
    val releaseKeystore = providers.gradleProperty("aioKeystore")
        .orElse(providers.environmentVariable("AIO_KEYSTORE"))
    signingConfigs {
        if (releaseKeystore.isPresent) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = providers.gradleProperty("aioKeystorePassword")
                    .orElse(providers.environmentVariable("AIO_KEYSTORE_PASSWORD")).getOrElse("android")
                keyAlias = providers.gradleProperty("aioKeyAlias").getOrElse("androiddebugkey")
                keyPassword = providers.gradleProperty("aioKeyPassword")
                    .orElse(providers.environmentVariable("AIO_KEYSTORE_PASSWORD")).getOrElse("android")
            }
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
            // Signed with -PaioKeystore when provided (see
            // signingConfigs above), otherwise the debug key.
            signingConfig = if (releaseKeystore.isPresent) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    // JVM unit tests for the pure decision logic in usb/ (no device, no emulator).
    testImplementation("junit:junit:4.13.2")
}

