plugins {
    id("com.android.application") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "2.0.20"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20"
}

// Keep build output outside the project folder so the Kotlin compiler
// never scans generated files in the root.
layout.buildDirectory.set(file("/tmp/punjabi-build"))

// Launcher icon resources are generated at configure time, so the project stays flat.
val genRes = File("/tmp/punjabi-build/generated/res")
File(genRes, "mipmap-anydpi-v26").apply {
    mkdirs()
    File(this, "ic_launcher.xml").writeText("""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_bg" />
    <foreground android:drawable="@drawable/ic_launcher_fg" />
</adaptive-icon>
""")
}
File(genRes, "drawable").apply {
    mkdirs()
    File(this, "ic_launcher_fg.xml").writeText("""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="#FFFFFF"
        android:strokeWidth="6"
        android:strokeLineCap="round"
        android:fillColor="#00000000"
        android:pathData="M54,30 A24,24 0 1,1 53.9,30 Z" />
    <path
        android:strokeColor="#FFFFFF"
        android:strokeWidth="6"
        android:strokeLineCap="round"
        android:pathData="M30,54 L78,54" />
    <path
        android:strokeColor="#FFFFFF"
        android:strokeWidth="6"
        android:strokeLineCap="round"
        android:pathData="M54,30 L54,78" />
</vector>
""")
}
File(genRes, "values").apply {
    mkdirs()
    File(this, "ic_launcher_colors.xml").writeText("""<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_bg">#6B5A1E</color>
</resources>
""")
}

android {
    namespace = "com.example.punjabibrowser"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.punjabibrowser"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

    sourceSets {
        getByName("main") {
            manifest.srcFile("AndroidManifest.xml")
            java.srcDirs(".")
            res.srcDirs(genRes)
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
