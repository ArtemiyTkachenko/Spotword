import com.android.build.api.variant.impl.VariantOutputImpl
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)

    // Enables Compose inspection during Android debugging without entering release builds.
    debugImplementation(libs.compose.uiTooling)
}

private val APP_FILE_NAME = "Spotword"

// Release signing values stay outside Git; see docs/release.md.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use(::load)
    }
}

android {
    namespace = "com.artkachenko.livetextfinder"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.artkachenko.spotword"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        if (!keystoreProperties.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint {
        // The camera implementation lives in the shared Android library.
        checkDependencies = true
    }
    buildFeatures {
        compose = true
    }
}

// Names APKs Spotword-<versionName>-<versionCode>-<channel>.apk, where debug builds are "dev"
// and release builds "prod". AGP exposes the output name only on its internal output class; if a
// future AGP drops it, the cast fails quietly and the default names return.
androidComponents {
    onVariants { variant ->
        val channel = when (variant.buildType) {
            "debug" -> "dev"
            "release" -> "prod"
            else -> variant.name
        }
        variant.outputs.forEach { output ->
            (output as? VariantOutputImpl)?.outputFileName?.set(
                output.versionName.zip(output.versionCode) { name, code ->
                    "$APP_FILE_NAME-$name-$code-$channel.apk"
                },
            )
        }
    }
}
