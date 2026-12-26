import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.recallingmemories"
    compileSdk = 35

    val localProperties = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    val amapApiKey = localProperties.getProperty("AMAP_API_KEY")
        ?: System.getenv("AMAP_API_KEY")
        ?: ""

    val signingPropertiesFile = rootProject.file("app/signing.properties")
    val signingProperties = Properties().apply {
        if (signingPropertiesFile.exists()) {
            signingPropertiesFile.inputStream().use { load(it) }
        }
    }

    defaultConfig {
        applicationId = "com.recallingmemories"
        minSdk = 26
        targetSdk = 35
        versionCode = 100
        versionName = "0.2.0"

        manifestPlaceholders["AMAP_API_KEY"] = amapApiKey
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("localTestRelease") {
            if (signingPropertiesFile.exists()) {
                storeFile = file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (signingPropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("localTestRelease")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Vosk/JNA 仅保留 64 位 ABI（arm64-v8a 真机 + x86_64 模拟器），
            // 去掉已淘汰的 32 位 / MIPS 库，避免 APK 无谓膨胀。
            excludes += listOf(
                "lib/mips/**",
                "lib/mips64/**",
                "lib/armeabi/**",
                "lib/armeabi-v7a/**",
                "lib/x86/**"
            )
        }
    }
}

dependencies {
    // Core
    implementation(libs.core.ktx)
    // AppCompat
    implementation(libs.appcompat)

    // 应用锁生物识别（指纹/面容）
    implementation(libs.biometric)

    // Compose BOM
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.activity)
    debugImplementation(libs.compose.ui.tooling)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation)

    // Navigation
    implementation(libs.navigation.compose)

    // Glance (Widgets)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    // Lifecycle
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.runtime.ktx)

    // Image loading
    implementation(libs.coil.compose)

    // 高德地图 SDK：3dmap 已内置定位能力（com.amap.api.location.AMapLocationClient 等），
    // 无需单独引入 location artifact（否则与 3dmap 重复冲突）。
    // 定位不依赖 Google Play Services，国产无 GMS 设备也能获取位置，
    // 避免 FusedLocationProviderClient 在真我/OPPO 上 getCurrentLocation 永不回调、一直加载。
    implementation("com.amap.api:3dmap:9.8.2")

    // Coroutines
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)

    // Splash Screen
    implementation(libs.splashscreen)

    // WorkManager
    implementation(libs.work.runtime)
    implementation(libs.work.hilt)
    ksp(libs.work.hilt.compiler)

    // Gson
    implementation(libs.gson)

    // 纯离线中文语音识别：Vosk 0.3.75 + JNA（本地 AAR，模型随 assets 打包，不联网、不依赖系统语音服务）
    implementation(files("libs/vosk-android-0.3.75.aar"))
    implementation(files("libs/jna-5.18.1.aar"))

    // Unit tests
    testImplementation("junit:junit:4.13.2")
}

ksp {
    // 导出 Room schema，便于版本升级时核对迁移。
    arg("room.schemaLocation", "$projectDir/schemas")
}
