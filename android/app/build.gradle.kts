import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun apiUrl(environment: String): String = Properties().apply {
    file("../config/$environment.properties").inputStream().use(::load)
}.getProperty("apiBaseUrl") ?: error("Missing $environment API URL")

val devSigningFile = file("../.signing/dev-release.properties")
val devSigning = Properties().apply { if (devSigningFile.exists()) devSigningFile.inputStream().use(::load) }
val prodSigningFile = file("../.signing/prod-release.properties")
val prodSigning = Properties().apply { if (prodSigningFile.exists()) prodSigningFile.inputStream().use(::load) }
val devLocal = Properties().apply {
    val local = file("../config/dev.local.properties")
    if (local.exists()) local.inputStream().use(::load)
}

android {
    namespace = "com.medsdata.android"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.medsdata.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "1.0.1"
    }
    signingConfigs {
        create("devTest") {
            if (devSigningFile.exists()) {
                storeFile = file("../.signing/dev-release.jks")
                storePassword = devSigning.getProperty("storePassword")
                keyAlias = devSigning.getProperty("keyAlias")
                keyPassword = devSigning.getProperty("keyPassword")
            }
        }
        create("production") {
            if (prodSigningFile.exists()) {
                storeFile = file("../.signing/prod-release.jks")
                storePassword = prodSigning.getProperty("storePassword")
                keyAlias = prodSigning.getProperty("keyAlias")
                keyPassword = prodSigning.getProperty("keyPassword")
            }
        }
    }
    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl("dev")}\"")
            buildConfigField("String", "GATE_ENTRY", "\"${devLocal.getProperty("gateEntry", "")}\"")
            manifestPlaceholders["cleartext"] = "true"
            signingConfig = signingConfigs.getByName("devTest")
        }
        create("prod") {
            dimension = "environment"
            buildConfigField("String", "API_BASE_URL", "\"${apiUrl("prod")}\"")
            buildConfigField("String", "GATE_ENTRY", "\"\"")
            manifestPlaceholders["cleartext"] = "false"
            signingConfig = signingConfigs.getByName("production")
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    testImplementation("junit:junit:4.13.2")
}
