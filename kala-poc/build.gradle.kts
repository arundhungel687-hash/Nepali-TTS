plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nepalitts.kalapoc"
    compileSdk = 35

    defaultConfig {
        // Match the ONNX Runtime ABI already shipped by Sherpa-ONNX in :app.
        // Keep this experiment isolated from production until combined loading
        // and TalkBack synthesis are separately verified.
        minSdk = 23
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
    // Same 1.28.2 runtime version as Sherpa-ONNX v2.0.4; isolated POC only.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.28.2")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
