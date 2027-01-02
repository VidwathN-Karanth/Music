import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The signing key never lives in the repository. It comes from keystore.properties on the
// owner's computer, or from environment variables that GitHub Actions fills from its secrets.
val keyProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun secret(name: String): String? = keyProps.getProperty(name) ?: System.getenv(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.vidwathnkaranth.songnotes"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.vidwathnkaranth.songnotes"
        minSdk = 29
        targetSdk = 36
        versionCode = 21
        versionName = "1.1.0"
    }

    signingConfigs {
        if (secret("SIGNING_STORE_FILE") != null) {
            create("release") {
                storeFile = file(secret("SIGNING_STORE_FILE")!!)
                storePassword = secret("SIGNING_STORE_PASSWORD")
                keyAlias = secret("SIGNING_KEY_ALIAS")
                keyPassword = secret("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        debug { applicationIdSuffix = ".debug" }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    dependenciesInfo { includeInApk = false }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.nav3.runtime)
    implementation(libs.nav3.ui)
    implementation(libs.datastore)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.serialization.json)
    implementation(libs.reorderable)
    implementation(libs.document.scanner)
    implementation(libs.profileinstaller)
    implementation(libs.jsoup)
    implementation(libs.app.update)
    testImplementation(libs.junit)
}
