import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// Đọc khóa API từ local.properties — file này Git không đẩy lên
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val geminiKey: String = (localProps.getProperty("GEMINI_API_KEY") ?: "")
    .trim()
    .trim('"')

android {
    namespace = "com.example.aistudymentor"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.aistudymentor"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Sinh ra hằng số BuildConfig.GEMINI_API_KEY để mã Kotlin đọc được
        buildConfigField("String", "GEMINI_API_KEY", "\"" + geminiKey + "\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    // Điều hướng giữa các màn hình (Phần D)
    implementation("androidx.navigation:navigation-fragment-ktx:2.8.4")
    implementation("androidx.navigation:navigation-ui-ktx:2.8.4")

    // Vòng đời + coroutine
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    // Firebase — BoM quyết định phiên bản, các dòng dưới không ghi version
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")

    // Cho phép dùng .await() với Task của Firebase
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // Gọi REST API tới Gemini
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
}
