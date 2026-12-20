plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI sets these from the repository secrets. Without them, the default debug key is used locally.
// A fixed key lets each new tester build install over the previous one.
val testerKeystorePath: String? = System.getenv("TESTER_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }

android {
    namespace = "com.ciphertunnel.app"
    compileSdk = 35

    signingConfigs {
        if (testerKeystorePath != null) {
            create("tester") {
                storeFile = file(testerKeystorePath)
                storePassword = System.getenv("TESTER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TESTER_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "cipher-tester"
                keyPassword = System.getenv("TESTER_KEYSTORE_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "com.ciphertunnel.app"
        minSdk = 26
        targetSdk = 35
        // Each CI run gets a higher number, so an installed tester build can always be upgraded.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 5
        versionName = "1.3.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    packaging {
        jniLibs {
            // Extract native libraries to disk: libdnstt.so is executed as a process.
            useLegacyPackaging = true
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
        debug {
            // Shrinking keeps the APK small (unused icons and library code are removed).
            // Keep rules for reflection-based engines live in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (testerKeystorePath != null) {
                signingConfig = signingConfigs.getByName("tester")
            }
        }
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


// The Xray aar ships ~28 MB of geoip/geosite data. The app's Xray config has no geo routing rules,
// so these files are never read. They are removed from the merged assets before packaging.
// If geo rules are added to XrayConfig later, delete this block.
tasks.matching { it.name == "mergeDebugAssets" }.configureEach {
    doLast {
        outputs.files.files.forEach { dir ->
            dir.walkTopDown()
                .filter { it.isFile && it.name.matches(Regex("geo.*\\.dat")) }
                .forEach { it.delete() }
        }
    }
}
