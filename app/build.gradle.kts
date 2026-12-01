plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

/** Single source of truth for the version: bump it to publish an update (see release workflow). */
val appVersion = "1.26.0"

/** 1.2.3 -> 10203, so versionCode always grows with versionName. */
fun versionCodeOf(name: String): Int =
    name.split(".").map { it.toInt() }.let { (major, minor, patch) -> major * 10000 + minor * 100 + patch }

/** Release signing comes from the environment (GitHub secret); see .github/workflows/release.yml. */
val signingPassword: String? = System.getenv("SIGNING_PASSWORD")
val signingStore = rootProject.file("signing/release.p12")

/** Sign-in helper address, from the STEAM_PROXY_URL repository variable (see release.yml). */
val steamProxyUrl: String = System.getenv("STEAM_PROXY_URL").orEmpty().trim()
    .also { require(it.isEmpty() || Regex("https://[A-Za-z0-9.-]+(/[A-Za-z0-9._/-]*)?").matches(it)) { "STEAM_PROXY_URL must be an https:// address" } }

android {
    namespace = "com.steamtracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.steamtracker"
        minSdk = 31
        targetSdk = 35
        versionCode = versionCodeOf(appVersion)
        versionName = appVersion
        buildConfigField("String", "UPDATE_REPO", "\"MOUGUI01001100/steam-achievement-tracker\"")
        // Sign-in helper (see proxy/README.md). Empty = every user must enter their own API key.
        buildConfigField("String", "STEAM_PROXY_URL", "\"${steamProxyUrl}\"")
    }

    signingConfigs {
        // One fixed key, so each new APK installs over the previous one.
        if (signingPassword != null && signingStore.exists()) {
            create("release") {
                storeFile = signingStore
                storePassword = signingPassword
                keyAlias = "steamtracker"
                keyPassword = signingPassword
                storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            // Shrinking stays off until it can be tested on a device.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.coil.compose)
    implementation(libs.haze)
    // Installs the startup profile (src/main/baseline-prof.txt) so the app starts faster from the first launch.
    implementation(libs.androidx.profileinstaller)
    // Guides open in an in-app browser sheet (Custom Tabs).
    implementation(libs.androidx.browser)
}
