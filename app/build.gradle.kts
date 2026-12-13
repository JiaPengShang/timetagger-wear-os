plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.timetagger.wear"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.timetagger.wear"
        minSdk = 30
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        
        // Use the support library for vector drawables
        vectorDrawables {
            useSupportLibrary = true
        }
    }


    buildTypes {
        release {
            // Enable code shrinking and obfuscation
            isMinifyEnabled = true
            // Enable resource shrinking
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    
    // Packaging options
    packaging {
        resources {
            excludes += listOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/ASL2.0",
                "META-INF/*.kotlin_module"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    useLibrary("wear-sdk")
    buildFeatures {
        compose = true
    }
}

configurations.all {
    // Exclude listenablefuture globally to avoid a clash with Guava
    exclude(group = "com.google.guava", module = "listenablefuture")
}

dependencies {

    implementation(platform(libs.compose.bom))
    implementation(libs.ui)
    implementation(libs.ui.tooling.preview)
    implementation(libs.compose.material)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.core.splashscreen)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
    debugImplementation(libs.ui.tooling)
    debugImplementation(libs.ui.test.manifest)
    
    // Tiles
    implementation(libs.tiles)
    implementation(libs.tiles.material)
    
    // Guava (required by Tiles)
    implementation(libs.guava)
    
    // ViewModel
    implementation(libs.lifecycle.viewmodel.compose)
    
    // Kotlin coroutines (Flow support)
    implementation(libs.kotlinx.coroutines.android)
}