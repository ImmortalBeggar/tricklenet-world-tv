plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

repositories {
    google()
    mavenCentral()
    maven { url = "https://jitpack.io" }
}

android {
    namespace = "com.tera.video"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tera.video"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("release") {
            val store = rootProject.file("keystore/tera-release.jks")
            storeFile = store
            storePassword = "teraradio123"
            keyAlias = "tera"
            keyPassword = "teraradio123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "video/program-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isMinifyEnabled = false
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

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.datastore.preferences)
    implementation("androidx.media3:media3-exoplayer:1.3.0")
    implementation("androidx.media3:media3-ui:1.3.0")
    // NewPipeExtractor — via JitPack (TrickleNet-inspired)
    implementation("com.github.team-newpipe:newpipe-extractor:latest.release")
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.media3.session)
}