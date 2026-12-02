plugins {
    alias(libs.plugins.android.application)
}

// Uygulama tamamen Java ile yazılmıştır; Kotlin / Compose kullanılmaz.
android {
    namespace = "com.eozgur.telefonsiparis"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.eozgur.telefonsiparis"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation(libs.junit)
}
