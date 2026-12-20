import java.io.File
import java.util.Properties
import org.gradle.api.GradleException
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val uploadPropertiesFile = rootProject.file("keystore.properties")
val uploadProperties = Properties()
if (uploadPropertiesFile.isFile) {
    uploadPropertiesFile.inputStream().use { stream -> uploadProperties.load(stream) }
}

fun resolveSigningValue(propKey: String, envKey: String): String? {
    return uploadProperties.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(propKey) as? String)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }
}

val resolvedStorePath = resolveSigningValue("storeFile", "SWEEP_STORE_FILE")
val resolvedStorePassword = resolveSigningValue("storePassword", "SWEEP_STORE_PASSWORD")
val resolvedKeyAlias = resolveSigningValue("keyAlias", "SWEEP_KEY_ALIAS")
val resolvedKeyPassword = resolveSigningValue("keyPassword", "SWEEP_KEY_PASSWORD")

fun locateStoreFile(path: String?): File? {
    if (path.isNullOrBlank()) return null
    val candidates = listOf(
        project.file(path),
        rootProject.file(path),
        File(path),
        File(rootProject.projectDir.parentFile, path),
    )
    return candidates.firstOrNull { it.isFile }
}

val uploadStoreFile: File? = locateStoreFile(resolvedStorePath)
val uploadSigningReady = uploadStoreFile != null &&
    !resolvedStorePassword.isNullOrBlank() &&
    !resolvedKeyAlias.isNullOrBlank() &&
    !resolvedKeyPassword.isNullOrBlank()

android {
    namespace = "com.rdf112.sweep"
    compileSdk = 36

    buildFeatures {
        compose = true
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.rdf112.midiastore"
        minSdk = 29
        targetSdk = 36
        versionCode = 38
        versionName = "3.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    signingConfigs {
        if (uploadSigningReady) {
            create("upload") {
                storeFile = requireNotNull(uploadStoreFile)
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "Midiastore Teste"
        }
        create("qa") {
            // Keep the physical-device QA install side-by-side with any owner's existing .debug app.
            initWith(getByName("debug"))
            applicationIdSuffix = ".qa"
            matchingFallbacks += listOf("debug")
        }
        release {
            ndk {
                abiFilters.clear()
                abiFilters += "arm64-v8a"
            }
            manifestPlaceholders["appLabel"] = "@string/app_name"
            // Ativa o otimizador R8 oficial do Google para redução de APK e geração de símbolos
            isMinifyEnabled = true
            isShrinkResources = true
            if (uploadSigningReady) {
                signingConfig = signingConfigs.getByName("upload")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    doFirst {
        if (!uploadSigningReady) {
            throw GradleException(
                "Release bloqueado: forneça keystore.properties localmente e o arquivo sweep-upload.jks correto."
            )
        }
    }
}

tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    dependsOn(":mediaOwnerTest:installDebug")
}

dependencies {
    implementation(project(":domain"))
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("com.android.billingclient:billing-ktx:9.2.1")
    implementation("com.google.android.play:review-ktx:2.0.2")
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-effect:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    // Play Services delivered model only. Do not replace with com.google.mlkit:face-detection.
    implementation("com.google.android.gms:play-services-mlkit-face-detection:17.1.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    implementation("androidx.sqlite:sqlite-bundled:2.6.2")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.1")
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta5")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core-ktx:1.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
}
