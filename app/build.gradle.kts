import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La clé est lue depuis local.properties (fichier ignoré par Git) et injectée
// seulement dans l'APK demandé, jamais dans les sources versionnées.
val injectedGroqKey = Properties().apply {
    val privateProps = rootProject.file("local.properties")
    if (privateProps.isFile) privateProps.inputStream().use { load(it) }
}.getProperty("SIRYX_GROQ_API_KEY", "").trim()
val escapedGroqKey = injectedGroqKey.replace("\\", "\\\\").replace("\"", "\\\"")

// SiryxCleaner — © Prince Simbi
android {
    namespace = "com.simbi.siryxcleaner"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.simbi.siryxcleaner"
        minSdk = 33          // Android 13 minimum
        targetSdk = 35
        versionCode = 13
        versionName = "3.8"
        buildConfigField("String", "BUNDLED_GROQ_API_KEY", "\"$escapedGroqKey\"")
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
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    // v3.3 : vraies icônes Material (micro, image, appareil photo, stop) dans le chat IA
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
}
