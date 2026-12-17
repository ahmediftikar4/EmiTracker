plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.emitracker"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Published identity follows the maker's domain (ifsite.in). Code stays in com.emitracker.
        applicationId = "in.ifsite.emitracker"
        minSdk = 26
        targetSdk = 37
        // Bump with every release: versionCode +1 each time; versionName is major.minor.patch
        // (minor for new features, patch for fixes). 1.1.0: People, other dues, person sharing.
        // 1.2.0: mark other dues paid or unpaid. 1.3.0: optional comment when marking a payment paid.
        // 1.4.0: export and import all data. 1.5.0: part payments.
        // 1.5.1: plain "ifsite.in" text instead of the ifSite badge in footers and share images.
        // 1.6.0: dues you owe to a person; no launch animation; new ifSite animation on About.
        versionCode = 8
        versionName = "1.6.0"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            // Lets the optimized build be installed for testing. Google Play rejects this key:
            // set up your own upload key (Build > Generate Signed App Bundle) before publishing.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
