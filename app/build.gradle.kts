import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Wersja = czas budowania (czas polski) w formacie RRMMDD.GGMM, np. 261212.0930
val buildTime: ZonedDateTime = ZonedDateTime.now(ZoneId.of("Europe/Warsaw"))
val rutcomVersion: String = System.getenv("RUTCOM_VERSION") ?: buildTime.format(DateTimeFormatter.ofPattern("yyMMdd.HHmm"))
val rutcomCode: Int = ((buildTime.toEpochSecond() - 1_765_000_000L) / 60L).toInt()

android {
    namespace = "pl.rutcom.panel"
    compileSdk = 35

    defaultConfig {
        applicationId = "pl.rutcom.panel"
        minSdk = 26
        targetSdk = 35
        versionCode = rutcomCode
        versionName = rutcomVersion
    }

    signingConfigs {
        create("rutcom") {
            val ks = System.getenv("RUTCOM_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("RUTCOM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RUTCOM_KEY_ALIAS")
                keyPassword = System.getenv("RUTCOM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ks = System.getenv("RUTCOM_KEYSTORE")
            signingConfig = if (ks != null && file(ks).exists()) signingConfigs.getByName("rutcom")
                            else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-sse:4.12.0")
    implementation("com.wireguard.android:tunnel:1.0.20230706")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")
}
