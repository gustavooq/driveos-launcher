import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.isFile) f.inputStream().use { load(it) }
}
val licenseApiUrl: String = (project.findProperty("DRIVEOS_LICENSE_API_URL") as? String)
    ?: localProps.getProperty("DRIVEOS_LICENSE_API_URL")
    ?: ""
val licenseApiKey: String = (project.findProperty("DRIVEOS_LICENSE_API_KEY") as? String)
    ?: localProps.getProperty("DRIVEOS_LICENSE_API_KEY")
    ?: ""
val telemetryApiUrl: String = (project.findProperty("DRIVEOS_TELEMETRY_API_URL") as? String)
    ?: localProps.getProperty("DRIVEOS_TELEMETRY_API_URL")
    ?: ""

android {
    namespace = "com.driveos.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.driveos.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "LICENSE_API_URL", "\"${licenseApiUrl.replace("\"", "\\\"")}\"")
        buildConfigField("String", "LICENSE_API_KEY", "\"${licenseApiKey.replace("\"", "\\\"")}\"")
        buildConfigField("String", "TELEMETRY_API_URL", "\"${telemetryApiUrl.replace("\"", "\\\"")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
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
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core-ui"))
    implementation(project(":core-telemetry"))
    implementation(project(":feature-music"))
    implementation(project(":feature-obd"))
    implementation(project(":feature-gps"))

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media:media:1.7.0")
    implementation("com.google.zxing:core:3.5.3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.json:json:20240303")
}
