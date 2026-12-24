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
val appVersionName = "1.1.9.1004"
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

    /**
     * 两个构建口味，版本号完全一致（versionCode 也一样）：
     *
     * - `github`：【在用】从 GitHub / Gitee 发布页下载的版本。保留「自己下载安装包、交给系统安装器」的能力，
     *   所以 `SELF_UPDATE = true`，清单里保留 REQUEST_INSTALL_PACKAGES。
     * - `fdroid`：【已停用，2026-12-10 决定不做 F-Droid 渠道】`SELF_UPDATE = false`，
     *   编译期就把「下载并覆盖安装」这条路关掉，更新统一引导到商店页；
     *   安装未知应用的权限在 fdroid 清单里被移除。代码留着，方便哪天想上商店时直接启用，
     *   日常构建与发布一律只用 `github`。
     */
    flavorDimensions += "channel"

    productFlavors {
        create("github") {
            dimension = "channel"
            buildConfigField("boolean", "SELF_UPDATE", "true")
            buildConfigField("String", "CHANNEL_LABEL", "\"GitHub\"")
        }
        create("fdroid") {
            dimension = "channel"
            buildConfigField("boolean", "SELF_UPDATE", "false")
            buildConfigField("String", "CHANNEL_LABEL", "\"F-Droid\"")
        }
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-opt-in=kotlin.RequiresOptIn")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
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
    // 仅 JVM 本地单元测试使用（测试跑在电脑上，不是 Android Runtime），不打进 APK
    testImplementation("org.json:json:20231013")
}

// 只在 arm64 / arm32 上跑的手机都装得上；无原生库，不需要 abiFilters










