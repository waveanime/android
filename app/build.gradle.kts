import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val envPropsText = providers.fileContents(rootProject.layout.projectDirectory.file(".env.properties")).asText.orNull
val envProps = Properties().apply {
    if (!envPropsText.isNullOrBlank()) {
        load(StringReader(envPropsText))
    }
}

val localPropsText = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
val localProps = Properties().apply {
    if (!localPropsText.isNullOrBlank()) {
        load(StringReader(localPropsText))
    }
}

fun waveConfig(key: String, defaultValue: String = ""): String {
    val fromEnvFile = envProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
    val fromLocal = localProps.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
    val fromGradle = providers.gradleProperty(key).orNull?.trim()?.takeIf { it.isNotEmpty() }
    return (fromEnvFile ?: fromLocal ?: fromGradle ?: defaultValue).replace("\"", "\\\"")
}

android {
    namespace = "com.waveanime"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.waveanime"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_BASE_URL", "\"${waveConfig("WAVEANIME_API_URL", "https://waveanime.fr/api")}\"")
        buildConfigField("String", "DISCORD_CLIENT_ID", "\"${waveConfig("WAVEANIME_DISCORD_CLIENT_ID")}\"")
        buildConfigField("String", "DISCORD_REDIRECT_URI", "\"${waveConfig("WAVEANIME_DISCORD_REDIRECT_URI", "https://waveanime.fr/api/auth/mobile-redirect")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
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

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}