plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.infina"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.infina.app"
        minSdk = 30
        targetSdk = 36
        versionCode = 14
        versionName = "0.9.0"
        ndk { abiFilters += "arm64-v8a" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        // Installs beside the real app with its own Linux, so testing never touches the user's sessions.
        // Only this build has the test hook.
        create("dev") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".dev"
            matchingFallbacks += "debug"
        }
        release {
            // Beta releases use the build machine's debug key. The final release gets its own key, so
            // Android will ask beta users to reinstall once.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    testBuildType = "dev"
    buildFeatures { compose = true; buildConfig = true }
    // PRoot and its loader must exist as real files in the native library directory to be executable.
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libproot*.so" } }
    androidResources { noCompress += "tgz"; generateLocaleConfig = true }
    lint {
        // Languages are filled in step by step, and a missing phrase falls back to English.
        disable += setOf("MissingTranslation", "MissingQuantity")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":runtime"))
    implementation(project(":terminal-view"))
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.12.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
