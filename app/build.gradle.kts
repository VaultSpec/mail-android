import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val localProperties: Properties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.vaultspec.mail"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.vaultspec.mail"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"

        // Production by default, debug builds too. Override with -PmailBaseUrl / -PcloudBaseUrl, or in debug builds
        // with mail.base.url / cloud.base.url in local.properties (emulator: http://10.0.2.2:8090 and :8080).
        val mailBaseUrl = (project.findProperty("mailBaseUrl") as String?) ?: "https://mail.vaultspec.me/mail-api"
        buildConfigField("String", "MAIL_BASE_URL", "\"$mailBaseUrl\"")
        // VaultSpec Cloud, where accounts live
        val cloudBaseUrl = (project.findProperty("cloudBaseUrl") as String?) ?: "https://api.vaultspec.in"
        buildConfigField("String", "CLOUD_BASE_URL", "\"$cloudBaseUrl\"")
    }

    buildTypes {
        debug {
            val mailBaseUrl = (project.findProperty("mailBaseUrl") as String?) ?: localProperties.getProperty("mail.base.url")
                ?: "https://mail.vaultspec.me/mail-api"
            buildConfigField("String", "MAIL_BASE_URL", "\"$mailBaseUrl\"")
            val cloudBaseUrl = (project.findProperty("cloudBaseUrl") as String?) ?: localProperties.getProperty("cloud.base.url")
                ?: "https://api.vaultspec.in"
            buildConfigField("String", "CLOUD_BASE_URL", "\"$cloudBaseUrl\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // X-Wing (ML-KEM-768 + X25519), Ed25519, ML-DSA-65, HKDF, SHA-3: the same primitives as Pass
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
}
