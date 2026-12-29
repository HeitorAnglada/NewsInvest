import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// segredos.properties: url, token (leitura), chave (AES-256 em hexadecimal), senha (da assinatura). Fica fora do código.
val seg = Properties().apply { rootProject.file("segredos.properties").inputStream().use { load(it) } }

android {
    namespace = "app.newsinvest.pessoal"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.newsinvest.pessoal"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
        for (k in listOf("url", "token", "chave")) buildConfigField("String", k.uppercase(), "\"${project.findProperty("teste.$k") ?: seg.getProperty(k)}\"")
        ndk { abiFilters += if (project.hasProperty("emulador")) listOf("x86_64") else listOf("arm64-v8a") }
    }
    buildFeatures { buildConfig = true }
    signingConfigs {
        create("pessoal") {
            storeFile = rootProject.file("newsinvest.jks")
            storePassword = seg.getProperty("senha")
            keyAlias = "newsinvest"
            keyPassword = seg.getProperty("senha")
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs["pessoal"] }
        debug { signingConfig = signingConfigs["pessoal"] }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.webkit:webkit:1.14.0")
    implementation("androidx.work:work-runtime-ktx:2.10.3")
    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
}
