plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.efimov_r.ultrabat"
    buildToolsVersion = "37.0.0"
    compileSdk = 37
    compileSdkMinor = 2
    defaultConfig {
        applicationId = "io.github.efimov_r.ultrabat"
        minSdk = 34 // замер — служба shortService, она есть с Android 14
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug") // своего ключа пока нет
        }
    }
}

val composeBomVersion = "2026.09.00"
val lifecycleVersion = "2.11.0"

dependencies {
    // AndroidX
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation("androidx.work:work-runtime:2.12.0")

    // Прямое соединение с AirPods за ключами: публичного API нет
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.2")

    // Compose
    implementation(platform("androidx.compose:compose-bom:$composeBomVersion"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
