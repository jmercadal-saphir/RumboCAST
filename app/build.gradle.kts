import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Versión: por defecto la del proyecto; en CI se pasa desde la etiqueta vX.Y.Z.
val rumboVersionName = (findProperty("rumboVersionName") as String?) ?: "0.1.0"
val rumboVersionCode = (findProperty("rumboVersionCode") as String?)?.toInt() ?: 100

// Firma release: keystore.properties en local (no se sube) o variables de entorno en CI.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signing(key: String, env: String): String? = keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.jmercadal.rumbo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jmercadal.rumbocast"
        minSdk = 26
        targetSdk = 35
        versionCode = rumboVersionCode
        versionName = rumboVersionName
    }

    signingConfigs {
        create("release") {
            signing("storeFile", "RUMBO_KEYSTORE_PATH")?.let { path ->
                storeFile = file(path)
                storePassword = signing("storePassword", "RUMBO_KEYSTORE_PASSWORD")
                keyAlias = signing("keyAlias", "RUMBO_KEY_ALIAS")
                keyPassword = signing("keyPassword", "RUMBO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else null
            // Solo móviles ARM (todos los Android actuales). La debug lleva además x86 para el emulador.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.maplibre.android)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.paho.mqtt)
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
