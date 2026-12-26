plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nepalitts.kalapoc"
    compileSdk = 35

    defaultConfig {
        // API 23 compatibility is required by the production app.
        // The POC uses the matching Sherpa ONNX native runtime plus the
        // official ONNX Runtime 1.28.2 Java/JNI bridge (no duplicate runtime).
        minSdk = 23
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // CI extracts the official 1.28.2 Java API from its pinned release archive.
    // Do not package its libonnxruntime.so: Sherpa already packages the exact
    // same native 1.28.2 runtime; only libonnxruntime4j_jni.so is added here.
    implementation(files("libs/onnxruntime-1.28.2.jar"))
    implementation("com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
