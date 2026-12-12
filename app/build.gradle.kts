import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun prop(key: String): String =
    localProps.getProperty(key) ?: providers.gradleProperty(key).get()

val updateManifestUrl = prop("lcontrol.updateManifestUrl")
require(updateManifestUrl.startsWith("https://")) { "lcontrol.updateManifestUrl debe usar HTTPS" }
// Solo en debug: servidor local para probar el actualizador (adb reverse tcp:8765 tcp:8765).
val updateManifestUrlDebug = providers.gradleProperty("lcontrol.updateManifestUrlDebug").getOrElse("http://localhost:8765/version.json")

// LControl AI: URL base del servicio propio (proxy que guarda la clave de Anthropic). Vacía = solo análisis local.
val aiBaseUrl = localProps.getProperty("lcontrol.aiBaseUrl") ?: providers.gradleProperty("lcontrol.aiBaseUrl").getOrElse("")
require(aiBaseUrl.isEmpty() || aiBaseUrl.startsWith("https://")) { "lcontrol.aiBaseUrl debe usar HTTPS" }
// Solo en debug: servidor local (adb reverse tcp:5080 tcp:5080).
val aiBaseUrlDebug = localProps.getProperty("lcontrol.aiBaseUrlDebug") ?: providers.gradleProperty("lcontrol.aiBaseUrlDebug").getOrElse("http://localhost:5080")

// Firma de release: keystore.properties (no versionado) con storeFile, storePassword, keyAlias, keyPassword
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.lcontrol.finanzas"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lcontrol.finanzas"
        minSdk = 26
        targetSdk = 36
        versionCode = prop("lcontrol.versionCode").toInt()
        versionName = prop("lcontrol.versionName")
        buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrl\"")
        buildConfigField("String", "LCONTROL_AI_URL", "\"${aiBaseUrl.trimEnd('/')}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("String", "UPDATE_MANIFEST_URL", "\"$updateManifestUrlDebug\"")
            buildConfigField("String", "LCONTROL_AI_URL", "\"${aiBaseUrlDebug.trimEnd('/')}\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.sqlite.ktx)
    implementation(libs.sqlcipher.android)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.androidx.room.testing)
}
