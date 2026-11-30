import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// Release signing is optional. A fresh clone must be able to build and run the
// debug app without the author's private keystore, so the signing config is
// only created when the values are present. Put them in local.properties
// (git-ignored) or export them:
//
//   nomad.keystore=/abs/path/to/release.keystore   NOMAD_KEYSTORE
//   nomad.keystorePassword=…                       NOMAD_KEYSTORE_PASSWORD
//   nomad.keyAlias=…                               NOMAD_KEY_ALIAS
//   nomad.keyPassword=…                            NOMAD_KEY_PASSWORD
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(property: String, env: String): String? =
    (localProperties.getProperty(property) ?: System.getenv(env))?.takeIf { it.isNotBlank() }

val releaseStorePath = signingValue("nomad.keystore", "NOMAD_KEYSTORE")
val releaseSigningAvailable = releaseStorePath != null && file(releaseStorePath).exists()

android {
    namespace = "eat.nomad.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "eat.nomad"
        minSdk = 26   // firebase-ai-ondevice requires >= 26
        targetSdk = 35
        versionCode = 18
        versionName = "0.2.11"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningAvailable) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = signingValue("nomad.keystorePassword", "NOMAD_KEYSTORE_PASSWORD")
                keyAlias = signingValue("nomad.keyAlias", "NOMAD_KEY_ALIAS")
                keyPassword = signingValue("nomad.keyPassword", "NOMAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (releaseSigningAvailable) signingConfig = signingConfigs.getByName("release")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigningAvailable) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // Core / Compose UI (you own this layer)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Local persistence for decoded menus / saved dishes
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Offline OCR (Latin + CJK) and offline phrase translation
    implementation(libs.camerax.core)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.japanese)
    implementation(libs.mlkit.text.recognition.korean)
    implementation(libs.mlkit.text.recognition.chinese)
    // ML Kit has no Arabic model: Tesseract reads Arabic-script menus offline.
    implementation(libs.tesseract4android)
    implementation(libs.mlkit.translate)

    // Firebase AI Logic — hybrid (on-device Gemini Nano + cloud fallback)
    implementation(libs.firebase.ai)
    implementation(libs.firebase.ai.ondevice)
    ksp(libs.firebase.ai.ksp.processor)
    implementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.appcheck.playintegrity)

    // WebView shell: secure-origin asset serving + document-start JS injection
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.exifinterface)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

tasks.withType<Test>().configureEach {
    testLogging {
        showStandardStreams = true
        events("passed", "failed", "skipped")
    }
}
