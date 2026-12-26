plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nepalitts.kalapoc"
    compileSdk = 35

    defaultConfig {
        // Isolated POC only; production :app does not depend on this module.
        // ONNX Runtime Android 1.28.0 requires API 24; this is isolated from :app.
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    // 1.28.0 is the published 1.28.x Android AAR on Maven Central.
    // It is only for API exploration; do not package beside Sherpa's native runtime.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.28.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
