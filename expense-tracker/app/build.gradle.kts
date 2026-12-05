plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.sha.mymoney"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.sha.mymoney"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "0.3.9"
    }
    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("LOGANTECH_KEYSTORE_PATH") ?: "logantech-release.jks")
            storePassword = System.getenv("LOGANTECH_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("LOGANTECH_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("LOGANTECH_KEY_PASSWORD") ?: ""
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("com.github.QWEA0:liquidglass:v2.0.11")
    implementation("io.github.kyant0:backdrop:1.0.2")
    implementation("androidx.compose.runtime:runtime:1.10.0")
    implementation("androidx.compose.ui:ui:1.10.0")
    implementation("androidx.compose.ui:ui-graphics:1.10.0")
    implementation("androidx.compose.foundation:foundation:1.10.0")
    implementation("androidx.compose.animation:animation:1.10.0")
}
