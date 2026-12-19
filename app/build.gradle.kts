plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// ---------------------------------------------------------------------------
// OPTIONAL built-in Firebase configuration.
// The app works fully WITHOUT Firebase. If these environment variables are set
// at build time (GitHub Actions does this from the GOOGLE_SERVICES_JSON secret),
// the APK ships with cloud sync pre-configured. Otherwise the user can import
// google-services.json from inside the app (Settings > Cloud Sync).
// ---------------------------------------------------------------------------
fun cleanEnv(name: String): String =
    (System.getenv(name) ?: "").trim().replace("\"", "").replace("\\", "")

val fbApiKey = cleanEnv("FIREBASE_API_KEY")
val fbAppId = cleanEnv("FIREBASE_APP_ID")
val fbProjectId = cleanEnv("FIREBASE_PROJECT_ID")

// ---------------------------------------------------------------------------
// OPTIONAL release signing (see docs/RELEASE_SIGNING.md). Never committed.
// ---------------------------------------------------------------------------
val releaseStoreFile = System.getenv("RELEASE_KEYSTORE_PATH") ?: ""
val releaseStorePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: ""
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: ""
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD") ?: ""
val hasReleaseSigning = releaseStoreFile.isNotBlank() && file(releaseStoreFile).exists() &&
    releaseStorePassword.isNotBlank() && releaseKeyAlias.isNotBlank()

android {
    namespace = "com.gharledger.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gharledger.app"
        minSdk = 26
        targetSdk = 35
        // Each GitHub Actions run gets a higher version number, so a new APK always installs as an update.
        val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = runNumber
        versionName = "1.0.$runNumber"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        buildConfigField("String", "FIREBASE_API_KEY", "\"$fbApiKey\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$fbAppId\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$fbProjectId\"")
    }

    signingConfigs {
        // A FIXED debug key, committed on purpose. GitHub Actions would otherwise create a new
        // random debug key on every run, and each new APK could not be installed over the old one
        // (Android would force an uninstall, which deletes the data on the phone).
        // This key is for debug builds only — it is not secret and gives no access to anything.
        getByName("debug") {
            storeFile = file("debug-signing.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword.ifBlank { releaseStorePassword }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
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
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Local database (source of truth — app works offline-only)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Optional cloud sync (only activated when the user configures Firebase)
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // On-device OCR (bundled model, works offline, free)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
