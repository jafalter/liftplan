plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "io.github.jafalter.liftplan"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.jafalter.liftplan"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    // Without these variables the release APK is not signed. CI sets them, see .github/workflows/ci.yml.
    val signingKeystore = providers.environmentVariable("SIGNING_KEYSTORE").orNull
    if (signingKeystore != null) {
        val permanentKey = signingConfigs.create("permanent") {
            storeFile = file(signingKeystore)
            storePassword = providers.environmentVariable("SIGNING_KEY_PASSWORD").get()
            keyAlias = "liftplan"
            keyPassword = storePassword
        }
        buildTypes.named("release") {
            signingConfig = permanentKey
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        // For the starter plan.
        getByName("main").assets.directories.add(rootDir.resolve("examples").path)
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
    }
}

ktlint {
    version = libs.versions.ktlint
    android = true
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
}
