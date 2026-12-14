plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "io.github.shihabxpro.rootvoice.tts"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        // The sherpa AAR ships libonnxruntime.so + libsherpa-onnx-jni.so for
        // every ABI; keep only what phones actually use.
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    api(project(":core:data"))
    implementation(libs.sherpa.onnx)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
