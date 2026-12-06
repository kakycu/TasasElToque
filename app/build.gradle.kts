import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val appVersionName = (project.findProperty("versionName") as String?)
    ?: System.getenv("VERSION_NAME")
    ?: "1.0.0"
val appVersionCode = ((project.findProperty("versionCode") as String?)
    ?: System.getenv("VERSION_CODE")
    ?: "1").toInt()

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val eltoqueToken = (
    localProperties.getProperty("eltoque.token")
        ?: System.getenv("ELTOQUE_TOKEN")
        ?: ""
    ).trim()

val releaseStorePath = System.getenv("RELEASE_STORE_FILE")
    ?: localProperties.getProperty("release.storeFile")
val releaseStorePassword = System.getenv("RELEASE_STORE_PASSWORD")
    ?: localProperties.getProperty("release.storePassword")
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")
    ?: localProperties.getProperty("release.keyAlias")
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")
    ?: localProperties.getProperty("release.keyPassword")

val hasReleaseSigning = !releaseStorePath.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    file(releaseStorePath).exists()

android {
    namespace = "com.unicorniosoftware.eltoquetasas"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.unicorniosoftware.eltoquetasas"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        val escapedToken = eltoqueToken
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        buildConfigField("String", "ELTOQUE_TOKEN", "\"$escapedToken\"")
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4")
}
