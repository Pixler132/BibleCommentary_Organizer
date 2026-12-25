plugins {
    id("com.android.application")
}

android {
    namespace = "com.pixler132.commentary"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pixler132.commentary"
        minSdk = 29          // ADR-0012
        targetSdk = 37
        versionCode = 1
        versionName = "0.1-books"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the debug key for now: this is a test build, not a release.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
