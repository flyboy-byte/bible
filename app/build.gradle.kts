plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.flyboybyte.bible"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.flyboybyte.bible"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.5.2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true // the updater compares against the installed version
    }
    sourceSets["main"].java.srcDir("../shared/kotlin")
    sourceSets["main"].resources.srcDir("../shared/resources")
    dependenciesInfo { includeInApk = false; includeInBundle = false }
}

dependencies {
    val compose = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(compose)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
