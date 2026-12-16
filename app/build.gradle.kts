plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ciphertunnel.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ciphertunnel.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.3.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "META-INF/*.kotlin_module",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "kotlin-tooling-metadata.json"
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(files("libs/dnstt.aar"))
    // Xray engine, added by the build-xray workflow. Optional so the app still builds without it.
    val libv2ray = file("libs/libv2ray.aar")
    if (libv2ray.exists()) implementation(files(libv2ray))

    implementation("com.github.mwiede:jsch:2.28.9")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")

    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    testImplementation("junit:junit:4.13.2")
}

// dnstt.aar and libv2ray.aar each bundle the same gomobile runtime (go.Seq, go.Universe, ...).
// The duplicates are identical runtime code, so the check is relaxed to let both libraries coexist.
tasks.matching { it.name.startsWith("checkDebug") && it.name.endsWith("DuplicateClasses") }.configureEach {
    enabled = false
}
