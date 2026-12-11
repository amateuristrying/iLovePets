import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val apiUrl = providers.gradleProperty("petsApiUrl").orElse("").get().trimEnd('/')
require(
    apiUrl.isEmpty() || (apiUrl.startsWith("https://") ||
        Regex("http://10\\.0\\.2\\.2(?::[0-9]+)?").matches(apiUrl)) &&
        URI(apiUrl).let { it.host != null && it.userInfo == null && it.query == null && it.fragment == null }
) { "petsApiUrl must be an HTTPS URL or the Android emulator development address." }

// Website APKs are signed in CI with the iLovePets release key, passed as environment variables:
// ILOVEPETS_KEYSTORE_PATH, ILOVEPETS_KEYSTORE_PASSWORD, ILOVEPETS_KEY_ALIAS and ILOVEPETS_KEY_PASSWORD.
// Without them, release builds are signed with the debug key so they still install locally.
val releaseKeystore = System.getenv("ILOVEPETS_KEYSTORE_PATH")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.ilovepets.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.ilovepets.app"
        minSdk = 26
        targetSdk = 36
        // CI passes -PversionCode / -PversionName from the release tag.
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 3
        versionName = (findProperty("versionName") as String?) ?: "0.3.0"
        buildConfigField("String", "PETS_API_URL", "\"$apiUrl\"")
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("ILOVEPETS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ILOVEPETS_KEY_ALIAS")
                keyPassword = System.getenv("ILOVEPETS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.navigation:navigation-compose:2.10.2")
}
