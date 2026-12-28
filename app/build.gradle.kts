plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nepalitts.app"
    compileSdk = 35

    signingConfigs {
        getByName("debug") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    defaultConfig {
        applicationId = "com.nepalitts.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 4
        versionName = "2.0.0-alpha02"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Default build includes all supported ABIs. CI may request a smaller
        // ARM64-only APK without the later block re-adding other architectures.
        ndk {
            abiFilters.clear()
            if (providers.gradleProperty("arm64Only").orNull == "true") {
                abiFilters += "arm64-v8a"
            } else {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
            }
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir("src/main/jniLibs")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    buildFeatures { viewBinding = true }

    packaging {
        jniLibs { useLegacyPackaging = false }
        resources {
            excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1")
        }
    }
}

dependencies {
    // Sherpa supplies the existing offline Piper VITS path and shared native ORT runtime.
    implementation("com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4")
    // Matching ONNX Runtime Java API; its JNI bridge is extracted by CI.
    // Do not package a second libonnxruntime.so: Sherpa already bundles 1.28.2.
    implementation(files("libs/onnxruntime-1.28.2.jar"))
    implementation("com.github.csukuangfj.piper-phonemize:piper-phonemize:v1.6.1")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.code.gson:gson:2.11.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
