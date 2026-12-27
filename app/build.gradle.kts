import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val sdk = (findProperty("compileSdk") as String?)?.toInt() ?: 37

android {
    namespace = "red.elevated.riptide"
    compileSdk = sdk

    defaultConfig {
        applicationId = "red.elevated.riptide"
        minSdk = 29 // Android 10: the first with gesture exclusion for the strips
        targetSdk = sdk
        versionCode = 1 // major * 10000 + minor * 100 + patch
        versionName = "0.0.1-alpha"
    }

    // The release key: RIPTIDE_KEYSTORE and its passwords, else the file ~/.android/riptide/release.properties
    // (storeFile, storePassword, keyAlias, keyPassword) on a developer's machine. Releases signed with it install
    // over each other. Without either the release is signed with this machine's debug key.
    val keyFile = File(System.getProperty("user.home"), ".android/riptide/release.properties")
    val keyProps = Properties().apply { if (keyFile.isFile) keyFile.inputStream().use { load(it) } }
    fun key(env: String, prop: String): String? =
        System.getenv(env)?.takeIf { it.isNotBlank() } ?: keyProps.getProperty(prop)?.takeIf { it.isNotBlank() }
    val releaseKeystore = key("RIPTIDE_KEYSTORE", "storeFile")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = key("RIPTIDE_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = key("RIPTIDE_KEY_ALIAS", "keyAlias")
                keyPassword = key("RIPTIDE_KEY_PASSWORD", "keyPassword") ?: key("RIPTIDE_KEYSTORE_PASSWORD", "storePassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (releaseKeystore != null) "release" else "debug")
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

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}")
    }

    testOptions {
        // The gesture tests run on the PC: Android classes they only pass through answer with defaults.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
    // The real org.json: the one in android.jar is only a stub on the PC.
    testImplementation(libs.org.json)
}
