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
        versionCode = 39
        versionName = "1.12.13"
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
    implementation(files("libs/zxing.jar"))
    implementation("com.android.billingclient:billing:9.2.1")
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.8.22")
}

configurations.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
}
