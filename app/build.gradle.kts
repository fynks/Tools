import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// ---------------------------------------------------------------------------
// Optional release signing.
// CI (and local release builds) can provide a keystore either through
// environment variables (preferred in CI):
//   TOOLS_KEYSTORE_FILE, TOOLS_KEYSTORE_PASSWORD, TOOLS_KEY_ALIAS, TOOLS_KEY_PASSWORD
// or through an untracked keystore.properties file in the repo root:
//   storeFile=...  storePassword=...  keyAlias=...  keyPassword=...
// When neither is present the release build is left unsigned (local builds).
// ---------------------------------------------------------------------------
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun signingValue(propertyName: String, envName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "TOOLS_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "TOOLS_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "TOOLS_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "TOOLS_KEY_PASSWORD")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

// CI passes -PappVersionName/-PappVersionCode derived from the release
// tag (see .github/workflows/build.yml). Local and PR builds use defaults.
val appVersionCode = project.findProperty("appVersionCode")?.toString()?.toIntOrNull() ?: 1
val appVersionName = project.findProperty("appVersionName")?.toString()?.takeIf { it.isNotBlank() } ?: "1.0.0"

android {
    namespace = "com.fynks.tools"
    // Android 17 platform 37.2. Compose 1.13 and Coil 3.7 require it.
    // targetSdk stays 36: phones on Android 15/16 are unaffected either way.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    // Pin instead of AGP's default (36.0.0): 37.0.0 is what CI installs,
    // so local and CI builds use identical build tools.
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.fynks.tools"
        // Android 14+. HyperOS 2 (Android 15) is the oldest target we test,
        // and the higher floor removes every pre-14 code path.
        minSdk = 34
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = false
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("ci") {
                storeFile = rootProject.file(requireNotNull(releaseStoreFile))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Full R8 optimisation + resource shrinking: dead code and unused
            // resources never reach the APK. The app is pure Kotlin/Java with
            // no native libraries, so it is 16 KB page-size safe by design.
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("ci")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/NOTICE.md",
                "/META-INF/NOTICE.markdown"
            )
        }
        // Pure-Kotlin app: nothing to page-align, keep the modern behaviour.
        jniLibs.useLegacyPackaging = false
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        // Linting third-party dependencies costs minutes and has never
        // produced an actionable finding for this app; analyse our code.
        checkDependencies = false
        // Descriptive text is set through Compose semantics, and the app has
        // no translatable UI surfaces beyond the launcher-config strings.
        disable += setOf("MissingTranslation", "ExtraTranslation")
    }
}

// No kotlin {} block: AGP 9 built-in Kotlin derives the bytecode target
// from compileOptions above (Java 21).

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    // Links open in Chrome Custom Tabs instead of leaving the app.
    implementation(libs.androidx.browser)
    // Ships a baseline profile so the cold-start path is AOT-compiled.
    implementation(libs.androidx.profileinstaller)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)

    // Image loading for Markdown images (local files, content URIs, https).
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // CommonMark parsing (spec-compliant, tiny, no WebView) + GFM extensions.
    implementation(libs.commonmark)
    implementation(libs.commonmark.ext.gfm.tables)
    implementation(libs.commonmark.ext.gfm.strikethrough)
    implementation(libs.commonmark.ext.task.list.items)

    // Page titles for saved links (images are never fetched).
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    // Typed JSON for the legacy-data import and the page-metadata parsing.
    implementation(libs.kotlinx.serialization.json)

    // Link library and recents live in Room; settings in DataStore.
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)


    testImplementation(libs.junit)
}
