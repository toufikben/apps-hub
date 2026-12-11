plugins {
    id("com.android.application")
}

android {
    namespace = "dz.guardian.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "dz.guardian.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0-proto"
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("GUARDIAN_KEYSTORE") ?: "../../guardianapp/upload.keystore"
            storeFile = file(ksPath)
            storePassword = System.getenv("GUARDIAN_STORE_PASS") ?: ""
            keyAlias = System.getenv("GUARDIAN_KEY_ALIAS") ?: "upload"
            keyPassword = System.getenv("GUARDIAN_KEY_PASS") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Framework-only build: no external dependencies by design.
}
