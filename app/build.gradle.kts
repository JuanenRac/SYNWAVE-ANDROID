// =============================================================================
// SYNWAVE - app/build.gradle.kts
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "es.electrohobby3d.synwave"
    compileSdk = 37
    defaultConfig {
        applicationId = "es.electrohobby3d.synwave"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "0.0.6"
    }
    buildFeatures { compose = true }
    // Each test is named in the log, so that their number can be read from a run.
    testOptions { unitTests.all { it.testLogging { events("passed", "skipped", "failed") } } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    // Lint stops a release build when the old Fragment that the Data Layer brings is used with activity results.
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    // The Data Layer of Wear OS, to hand the session over to the watch.
    implementation("com.google.android.gms:play-services-wearable:20.0.1")
    testImplementation("junit:junit:4.13.2")
    // The unit tests run without Android, whose own org.json is only a stub there.
    testImplementation("org.json:json:20250517")
}
