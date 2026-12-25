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
        // Each build gets a higher versionCode, so a newer build is always an update (ADR-0017):
        // minutes since 2026-12-01 UTC. Fits in an Int for about 4,000 years.
        versionCode = ((System.currentTimeMillis() / 1000 - 1796083200L) / 60).toInt()
        versionName = "0.3-updater"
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

dependencies {
    // The player (ADR-0012): ExoPlayer inside a MediaSessionService. Latest stable on 2026-12-25.
    val media3 = "1.11.2"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-session:$media3")
    // The queue screen: drag to reorder with ItemTouchHelper (ADR-0013).
    implementation("androidx.recyclerview:recyclerview:1.4.0")
}
