plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.mplayer"
    compileSdk = 36

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    defaultConfig {
        applicationId = "app.mplayer"
        minSdk = 26
        targetSdk = 36
        val buildNumber = (System.getenv("MPLAYER_BUILD_NUMBER")?.toIntOrNull() ?: 92)
        val releaseNumber = (buildNumber - 93).coerceAtLeast(1)
        versionCode = 10 + releaseNumber
        versionName = "${1 + releaseNumber / 10}.${releaseNumber % 10}"
    }

    signingConfigs {
        create("release") {
            storeFile = file("mplayer-release.jks")
            storePassword = System.getenv("MPLAYER_KEY_PASSWORD")
            keyAlias = "mplayer"
            keyPassword = System.getenv("MPLAYER_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))

    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-common:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")
}
