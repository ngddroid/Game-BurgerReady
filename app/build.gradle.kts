plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.ngstudio.burgerready"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ngstudio.burgerready"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Godot's native engine ships for phones only (keeps the APK small); x86 devices use the classic engine.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        debug {
            // Debug-only: tapping a locked level offers a (mock) rewarded ad that unlocks it.
            buildConfigField("boolean", "DEBUG_AD_UNLOCK", "true")
            buildConfigField("boolean", "DEBUG_TOOLS", "true")
        }
        release {
            buildConfigField("boolean", "DEBUG_AD_UNLOCK", "false")
            buildConfigField("boolean", "DEBUG_TOOLS", "false")
            // Signed with the debug key until a release keystore is provided (local testing only).
            signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = true
            }
            proguardFiles("proguard-godot.pro")
            // Crashlytics keeps running in release (that's the point), but skip the build-time
            // mapping-file upload for now: it needs network + a real Firebase app, and the
            // release is still signed with the debug key. Turn on before publishing to get
            // deobfuscated release stack traces.
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        noCompress += listOf("bvm", "wav", "pck")
    }
    packaging {
        // Godot's engine library is ~71 MB per ABI uncompressed; compressed in the APK it is ~24 MB.
        jniLibs { useLegacyPackaging = true }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        // Firebase BOM 35.2.0 pulls Play Services libs compiled with a newer Kotlin
        // (metadata 2.4.0) than this module's Kotlin 2.2.10. The APIs are compatible;
        // allow consuming the newer metadata instead of failing the build.
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    // Godot 4.7.2 draws gameplay (docs/GODOT_UPGRADE_PLAN.md)
    implementation(libs.godot.lib)
    testImplementation(libs.org.json)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("com.google.firebase:firebase-messaging")
    // Google Play In-App Updates (flexible flow).
    implementation("com.google.android.play:app-update:2.1.0")
}