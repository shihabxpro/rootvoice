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
    // `@aar` is required: the Ivy repo is artifact-only, so Gradle would
    // otherwise look for sherpa-onnx-2.0.4.jar and 404 on the release asset.
    implementation("k2fsa.sherpa:sherpa-onnx:${libs.versions.sherpaOnnx.get()}@aar")
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
