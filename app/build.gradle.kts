import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.nevkythera.neva"
    compileSdk = 37
    // 依赖库（Compose 1.13 等）要求 compileSdk >= 37.1，用 minor=2 满足
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.Nevkythera.Neva"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // 实验性签名配置：密钥文件与密码均为本地私有，不入库。
    // 显式读取被 .gitignore 排除的 local.properties（或环境变量），仓库中不含任何明文凭据。
    val localKeystoreProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    signingConfigs {
        create("experimental") {
            localKeystoreProps.getProperty("neva.keystore.file")?.let { storeFile = file(it) }
            storePassword = localKeystoreProps.getProperty("neva.keystore.password")
                ?: System.getenv("NEVA_KEYSTORE_PASSWORD") ?: ""
            keyAlias = localKeystoreProps.getProperty("neva.keystore.alias")
                ?: System.getenv("NEVA_KEYSTORE_ALIAS") ?: ""
            keyPassword = localKeystoreProps.getProperty("neva.keystore.keypassword")
                ?: System.getenv("NEVA_KEYSTORE_KEYPASSWORD") ?: ""
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("experimental")
        }
        release {
            // 精简 APK：开启 R8 代码压缩与资源压缩，剔除未引用的代码/资源
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("experimental")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.activity.compose)
    implementation(libs.wear.compose.material3)
    implementation(libs.wear.compose.foundation)
    implementation(libs.wear.compose.navigation)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.tooling.preview)

    // Ktor 网络栈：BOM 统一版本 + Android(OkHttp) 引擎 + JSON 序列化
    implementation(platform(libs.ktor.bom))
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
}

// ===== 构建产物发布：统一放到 /workspace/构建产物 =====
val artifactDir = file("/workspace/构建产物")
val versionName = android.defaultConfig.versionName ?: "unknown"

/**
 * 发布 release APK：
 * 采用纯数字命名（如 Neva-2.apk），每出一个新包序号 +1；序号从目录里已有 Neva-<数字>.apk 的最大值自动递增。
 * 新包发布后删除目录中其余旧包，只保留最新一个产物。
 */
val publishReleaseArtifact = tasks.register("publishReleaseArtifact") {
    group = "build"
    description = "将 release APK 以数字序号发布到 /workspace/构建产物，并删除旧产物"
    dependsOn("assembleRelease")
    doLast {
        artifactDir.mkdirs()
        val nextNumber = ((artifactDir.listFiles()
            ?.mapNotNull { Regex("Neva-(\\d+)\\.apk").find(it.name)?.groupValues?.get(1)?.toIntOrNull() }
            ?.maxOrNull() ?: 0) + 1)
        val apk = file("build/outputs/apk/release/app-release.apk")
        check(apk.exists()) { "release APK 不存在，请先执行 assembleRelease" }
        val out = artifactDir.resolve("Neva-${nextNumber}.apk")
        apk.copyTo(out, overwrite = true)
        // 新包发布后删除旧包，只保留最新产物（序号仍按最大值递增，不会回退）。
        artifactDir.listFiles()
            ?.filter { it.name != out.name && Regex("Neva-\\d+\\.apk").matches(it.name) }
            ?.forEach { it.delete() }
        println("构建产物已发布：${out}")
    }
}

// assembleRelease 完成后自动发布，确保每次出包都走统一目录
// AGP 延迟注册任务，用 matching 避免在配置期找不到任务
tasks.matching { it.name == "assembleRelease" }.configureEach {
    finalizedBy(publishReleaseArtifact)
}

