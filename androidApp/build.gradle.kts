import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.googleServices) apply false
}

// Not in Git. Without it the app builds and runs, but gets no alerts.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

// The Play upload key. Not in Git either. Without it the release bundle is built unsigned.
val signing = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.adil.almanac"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.adil.almanac"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 3
        versionName = "1.0.2"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (!signing.isEmpty) create("upload") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }
    buildTypes {
        debug {
            // The backend runs on the computer and is reached with: adb reverse tcp:8000 tcp:8000
            buildConfigField("String", "BASE_URL", "\"http://localhost:8000\"")
            manifestPlaceholders["plainHttp"] = "true"
        }
        release {
            signingConfig = signingConfigs.findByName("upload")
            // Firebase Hosting. The backend uploads each edition there as plain files.
            buildConfigField("String", "BASE_URL", "\"https://almanac-ai-news.web.app\"")
            manifestPlaceholders["plainHttp"] = "false"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // The same as release, with test alerts and the sample edition. Use it to judge smoothness on a phone.
        create("trial") {
            initWith(getByName("release"))
            // Sits beside the real app on a phone, as "Almanac test".
            applicationIdSuffix = ".test"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    sourceSets {
        // One real saved response, so these builds can run without the backend. Never in release.
        getByName("debug").assets.srcDir("src/sample/assets")
        getByName("trial").assets.srcDir("src/sample/assets")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
