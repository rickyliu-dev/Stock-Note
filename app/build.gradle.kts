import com.android.build.api.variant.ResValue
import com.google.firebase.appdistribution.gradle.firebaseAppDistribution
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    id("com.google.gms.google-services")
    id("com.google.firebase.appdistribution")
}

android {
    namespace = "com.example.stock"
    compileSdk = 36

    // 1. 先讀取 local.properties
    val localProperties = Properties()
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { localProperties.load(it) }
    }

    // 本機讀 local.properties；GitHub Actions 沒有 local.properties，改讀 Gradle 屬性
    // （workflow 用 ORG_GRADLE_PROJECT_<名稱> 環境變數從 GitHub Secrets 帶進來）
    fun localOrGradleProperty(localKey: String, gradleKey: String): String? =
        localProperties.getProperty(localKey) ?: providers.gradleProperty(gradleKey).orNull

    // 只有 CI 會帶：自動打包時的 versionCode、personal 版的測試者 email、版本說明檔
    val versionCodeOverride = providers.gradleProperty("versionCodeOverride").orNull?.toInt()
    val firebaseTesters = providers.gradleProperty("firebaseTesters").orNull
    val firebaseReleaseNotesFile = providers.gradleProperty("firebaseReleaseNotesFile").orNull

    // 2. 設定簽名配置
    signingConfigs {
        create("sharedDebug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }

        create("release") {
            storeFile = rootProject.file("keystore/release_key.keystore")
            storePassword = localOrGradleProperty("release.storePassword", "releaseStorePassword")
            keyAlias = localOrGradleProperty("release.keyAlias", "releaseKeyAlias")
            keyPassword = localOrGradleProperty("release.keyPassword", "releaseKeyPassword")
        }
    }

    defaultConfig {
        applicationId = "com.example.stock"
        minSdk = 26
        targetSdk = 36
        versionCode = 23
        versionName = "0.4.13"
        // 自動打包時用 CI 的執行次數蓋過 versionCode（上面的數字不動，本機打包照舊用上面的）
        if (versionCodeOverride != null) {
            versionCode = versionCodeOverride
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 台股盤後資料的後端（卡 A1），兩個 flavor 共用
        buildConfigField("String", "MARKET_DATA_BASE_URL", "\"https://rickyliu-dev.github.io/tw-market-data/v1/\"")

        //noinspection WrongGradleMethod
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("sharedDebug")
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        getByName("release") {
            // 指定使用上面定義的 release 金鑰
            signingConfig = signingConfigs.getByName("release")

            isMinifyEnabled = false // 要正式上架則改為 true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            // Firebase App Distribution 配置（測試群組設在 basic flavor，只有 basicRelease 會發給家人）
            firebaseAppDistribution {
                artifactType = "APK"
                // CI 會把這次合進 master 的 commit 寫成檔案帶進來；本機打包照舊用固定文字
                if (firebaseReleaseNotesFile != null) {
                    releaseNotesFile = firebaseReleaseNotesFile
                } else {
                    releaseNotes = "第三版 Release 測試"
                }

                // 讓 Gradle 直接讀取這份憑證，跳過所有登入步驟
                serviceCredentialsFile = rootProject.file("app/credentials.json").absolutePath
            }
        }
    }

    // 3. 產品版本：personal（自己用，核心＋避險）、basic（只有核心）
    flavorDimensions += "edition"
    productFlavors {
        create("personal") {
            dimension = "edition"
            applicationIdSuffix = ".personal"
            // personal 版只發給自己：email 從 GitHub Secret 帶進來，不寫進公開的 repo
            if (firebaseTesters != null) {
                firebaseAppDistribution {
                    testers = firebaseTesters
                }
            }
        }
        create("basic") {
            dimension = "edition"
            firebaseAppDistribution {
                groups = "alpha-testers"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    // composeOptions {
    //     kotlinCompilerExtensionVersion = "1.5.10" // 請根據你的 Kotlin 版本調整
    // }

    packaging {
        resources {
            // 排除掉衝突的 META-INF 檔案
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/LICENSE"
            excludes += "/META-INF/LICENSE.txt"
            excludes += "/META-INF/license.txt"
            excludes += "/META-INF/NOTICE"
            excludes += "/META-INF/NOTICE.txt"
            excludes += "/META-INF/notice.txt"
            excludes += "/META-INF/ASL2.0"
            excludes += "/META-INF/*.kotlin_module"
        }
    }
}

androidComponents {
    onVariants { variant ->
        val baseName = if (variant.flavorName == "personal") "Stock Pro" else "Stock"
        val appName = if (variant.buildType == "debug") "$baseName (Debug)" else baseName
        variant.resValues.put(
            variant.makeResValueKey("string", "app_name"),
            ResValue(appName, null)
        )
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:34.12.0"))
    implementation("com.google.firebase:firebase-analytics")
    // --- Core & Lifecycle ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    testImplementation(libs.junit.junit)

    // --- Compose BOM & UI ---
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.reorderable)

    // --- Serialization & Storage ---
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.datetime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // --- DI (Hilt) ---
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // --- Background Work (自動備份) ---
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // --- 桌面小工具（2026-12-19，淨值和期貨估算維持率，只有 personal） ---
    "personalImplementation"(libs.androidx.glance.appwidget)

    // --- Google Services & Network ---
    implementation(libs.play.services.ads)
    implementation(libs.play.services.auth)
    implementation(libs.play.services.drive)
    implementation(libs.google.api.client.android)
    implementation(libs.google.api.services.drive)
    implementation(libs.guava)
    implementation(libs.firebase.auth)
    implementation(libs.okhttp)

    // --- Testing ---
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.sqlite.jdbc) // 遷移 SQL 測試（雜項 19），只在 JVM 單元測試用、不打包進 App
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}