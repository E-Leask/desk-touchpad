plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

fun resolveGitShortSha(): String {
    return try {
        val process = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .start()
        val sha = process.inputStream.bufferedReader().readText().trim()
        if (process.waitFor() == 0 && sha.matches(Regex("[0-9a-fA-F]{6,12}"))) sha else "dev"
    } catch (_: Exception) {
        "dev"
    }
}

val gitShortSha = resolveGitShortSha()

android {
    namespace = "com.desktouchpad"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.desktouchpad"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-$gitShortSha"

        buildConfigField("String", "GIT_SHA", "\"$gitShortSha\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            val ciKeystorePath = System.getenv("DEBUG_KEYSTORE_PATH")
            val ciStorePass = System.getenv("DEBUG_KEYSTORE_PASSWORD")
            val ciKeyAlias = System.getenv("DEBUG_KEY_ALIAS")
            if (!ciKeystorePath.isNullOrBlank() &&
                !ciStorePass.isNullOrBlank() &&
                !ciKeyAlias.isNullOrBlank() &&
                file(ciKeystorePath).exists()
            ) {
                storeFile = file(ciKeystorePath)
                storeType = "PKCS12"
                storePassword = ciStorePass
                keyAlias = ciKeyAlias
                keyPassword = ciStorePass
            }
        }
    }

    buildTypes {
        release {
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
        aidl = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}
