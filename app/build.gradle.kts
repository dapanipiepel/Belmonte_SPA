plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.proyectobelmonte1"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.proyectobelmonte1"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            val rawDebugBaseUrl = ((project.findProperty("DEBUG_BASE_URL") as String?)
                ?: "http://10.0.2.2:8080/").trim()
            val debugBaseUrl = if (rawDebugBaseUrl.endsWith("/")) rawDebugBaseUrl else "$rawDebugBaseUrl/"
            require(debugBaseUrl.startsWith("http://") || debugBaseUrl.startsWith("https://")) {
                "DEBUG_BASE_URL debe comenzar con http:// o https:// (actual: '$rawDebugBaseUrl')."
            }
            buildConfigField("String", "BASE_URL", "\"$debugBaseUrl\"")
        }
        release {
            val rawReleaseBaseUrl = ((project.findProperty("RELEASE_BASE_URL") as String?)
                ?: "https://api.belmonte.cl/").trim()
            val releaseBaseUrl = if (rawReleaseBaseUrl.endsWith("/")) rawReleaseBaseUrl else "$rawReleaseBaseUrl/"
            require(releaseBaseUrl.startsWith("https://")) {
                "RELEASE_BASE_URL debe usar HTTPS en builds release (actual: '$rawReleaseBaseUrl')."
            }
            buildConfigField("String", "BASE_URL", "\"$releaseBaseUrl\"")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Evita carrera de escritura concurrente sobre app/schemas/.../3.json al compilar debug y release en un mismo comando.
tasks.matching { it.name == "kspReleaseKotlin" }.configureEach {
    mustRunAfter(tasks.matching { it.name == "kspDebugKotlin" })
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.google.code.scanner)
    implementation(libs.zxing.core)

    // Comunicación con el backend y persistencia cifrada de sesión
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.androidx.datastore.preferences)

    // Firebase Cloud Messaging (FCM)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // Chrome Custom Tabs para flujo Webpay integración
    implementation(libs.androidx.browser)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
