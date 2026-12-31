import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
    id("androidx.room")
}

// The signing key lives outside git (keystore/, see keystore.properties) so every release
// installs over the one before it.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore/keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// The Firebase project the calendar shares with Glance. The file is not in git; without it ebb
// builds with a calendar that stays on the phone.
val firebase: Map<String, String> = file("google-services.json").takeIf { it.exists() }?.let { file ->
    val config = JsonSlurper().parse(file) as Map<*, *>
    val project = config["project_info"] as Map<*, *>
    val client = (config["client"] as List<*>).first() as Map<*, *>
    val webClient = (client["oauth_client"] as List<*>).map { it as Map<*, *> }
        .first { it["client_type"] == 3 }
    mapOf(
        "FIREBASE_APP_ID" to (client["client_info"] as Map<*, *>)["mobilesdk_app_id"] as String,
        "FIREBASE_API_KEY" to
                ((client["api_key"] as List<*>).first() as Map<*, *>)["current_key"] as String,
        "FIREBASE_PROJECT_ID" to project["project_id"] as String,
        "GOOGLE_WEB_CLIENT_ID" to webClient["client_id"] as String
    )
} ?: emptyMap()

android {
    namespace = "com.minimo.launcher"
    compileSdk = 37

    defaultConfig {
        // The namespace stays Minimo's, so newer Minimo versions still merge.
        applicationId = "dev.ebb.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 16
        versionName = "0.12.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        listOf(
            "FIREBASE_APP_ID", "FIREBASE_API_KEY", "FIREBASE_PROJECT_ID", "GOOGLE_WEB_CLIENT_ID"
        ).forEach { buildConfigField("String", it, "\"${firebase[it].orEmpty()}\"") }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    signingConfigs {
        create("ebb") {
            if (keystoreProperties.isNotEmpty()) {
                storeFile = rootProject.file("keystore/" + keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("password")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("password")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("ebb")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependenciesInfo {
        // No Google-encrypted dependency list in the APK.
        includeInApk = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))

    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-graphics")

    implementation("androidx.appcompat:appcompat:1.8.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.navigation:navigation-compose:2.10.2")

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-compiler:2.60.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.4.0")

    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")

    implementation("androidx.datastore:datastore-preferences:1.2.1")

    implementation("com.jakewharton.timber:timber:5.0.1")

    // Calendar sync with Glance
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
}
