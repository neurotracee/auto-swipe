import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) FileInputStream(keystorePropsFile).use { load(it) }
}

// 版本号沿用「主.次.修订.补丁」四段（与本地其他端一致）：
// 第四段是构建号，日常小修、打补丁、重新装机都递增它；
// 第三段只在「多出一整块独立能力」时才动，所以一个 1.1.8.x 能容纳几十次构建。
// 映射：主*1000000 + 次*10000 + 修订*100，再乘 1000，最后加第四段（构建号）。
// 第四段从 1000 起递增，所以 1.1.8.1000 < 1.1.8.1032 < 1.1.9.1000，单调不会判降级。
// 例：1.1.8.1032 → 1010801032。1.x / 2.0 都稳在 Android 上限 2100000000 以内，
// 真到 2.1 再换一次映射（那时 2.1 已经离得很远）。
val appVersionName = "1.1.8.1033"
val appVersionCode = appVersionName
    .split(".")
    .map { it.trim().toInt() }
    .let { (it[0] * 1_000_000 + it[1] * 10_000 + it[2] * 100) * 1000 + it[3] }

android {
    namespace = "com.neurotracee.autoswipe"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.neurotracee.autoswipe"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/*.kotlin_module"
            )
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    // Shizuku：用它的 shell 身份直接写 system settings 开无障碍，省掉插线跑 adb
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.24")
}

// 只在 arm64 / arm32 上跑的手机都装得上；无原生库，不需要 abiFilters










