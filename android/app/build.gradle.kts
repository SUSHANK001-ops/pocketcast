import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Signing config is loaded from keystore.properties (git-ignored) or env (CI).
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) load(FileInputStream(keystorePropsFile))
}

android {
    namespace = "com.sushanka.pocketcast"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sushanka.pocketcast"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        create("release") {
            val storePath = keystoreProps.getProperty("storeFile")
                ?: System.getenv("ANDROID_KEYSTORE_PATH")
            if (storePath != null && file(storePath).exists()) {
                storeFile = file(storePath)
                storePassword = keystoreProps.getProperty("storePassword")
                    ?: System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = keystoreProps.getProperty("keyAlias")
                    ?: System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = keystoreProps.getProperty("keyPassword")
                    ?: System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // No obfuscation/packing — AV/Play-review friendly and reproducible.
            isMinifyEnabled = false
            isShrinkResources = false
            val relSigning = signingConfigs.getByName("release")
            if (relSigning.storeFile != null) signingConfig = relSigning
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    // Keep the Kotlin stdlib aligned with the 2.2.20 compiler so transitive deps
    // can't drag in a newer-metadata stdlib than the compiler can read.
    constraints {
        implementation("org.jetbrains.kotlin:kotlin-stdlib:2.2.20")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.2.20")
    }

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")

    // Encrypted stream-key storage.
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // QR generation for pairing.
    implementation("com.google.zxing:core:3.5.3")

    // Multi-destination RTMP/RTMPS/SRT client (pedroSG94 RootEncoder).
    implementation("com.github.pedroSG94.RootEncoder:library:2.8.2")

    // JSON for the control channel. Pinned to versions whose Kotlin metadata the
    // 2.2.x compiler reads (avoids 'incompatible metadata version' errors).
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
