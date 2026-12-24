
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.hoisly.launcher"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.hoisly.launcher"
        minSdk = 31
        targetSdk = 37
        versionCode = 20105
        versionName = "2.2.1"

        // Size: no x86/x86_64 native libraries (emulators only); phones are arm.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // CI signs release builds with secrets supplied through the environment.
    // Debug builds must remain buildable locally without a release keystore.
    val releaseKeystore = providers.environmentVariable("HOISLY_KEYSTORE_FILE").orNull
    val releaseStorePassword = providers.environmentVariable("HOISLY_KEYSTORE_PASSWORD").orNull
    val releaseKeyAlias = providers.environmentVariable("HOISLY_KEY_ALIAS").orNull
    val releaseKeyPassword = providers.environmentVariable("HOISLY_KEY_PASSWORD").orNull
    val hasReleaseSigning = listOf(releaseKeystore, releaseStorePassword, releaseKeyAlias, releaseKeyPassword).all { !it.isNullOrBlank() }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(releaseKeystore))
                storeType = "PKCS12"
                storePassword = requireNotNull(releaseStorePassword)
                keyAlias = requireNotNull(releaseKeyAlias)
                keyPassword = requireNotNull(releaseKeyPassword)
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            isCrunchPngs = false
        }

        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            isCrunchPngs = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Without CI secrets the release APK is signed with the debug key, so it still installs for daily use (fast, R8-optimised).
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        noCompress += listOf("ttf")
    }

    // Size: compress native libraries inside the APK (the library module setting is ignored).
    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    buildFeatures {
        compose = true
        aidl = true
    }

    bundle {
        language {
            enableSplit = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":keyboard"))
    implementation(project(":glasmio-ui"))
    implementation(project(":glasmio-scaffold"))
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // XML Material3 theme resources used by Theme.IOSKeyboard in res/values/styles.xml.
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    // Installs the baseline profile on first run, also for APKs installed outside Play.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    // QR share/scan of presets: ZXing for encode+decode (offline, no Play services), CameraX for the live scanner.
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.mlkit:face-detection:16.1.7")
    // Automatic subject cut-out for the lock-screen depth effect (model is downloaded by Google Play services).
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("com.google.android.gms:play-services-base:18.5.0")
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")
    // Automatic subject cut-out for the Lock Screen depth effect (model is fetched by Google Play services).

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")

}
