import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    // AGP is already on the build classpath through buildSrc, so it is applied by id here.
    id("com.android.application")
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun hasSigningVars(): Boolean {
    return providers.environmentVariable("SIGNING_KEY_ALIAS").orNull != null &&
        providers.environmentVariable("SIGNING_KEY_PASSWORD").orNull != null &&
        providers.environmentVariable("SIGNING_STORE_FILE").orNull != null &&
        providers.environmentVariable("SIGNING_STORE_PASSWORD").orNull != null
}

val abiCodes = mapOf(
    "armeabi-v7a" to 1,
    "arm64-v8a" to 2,
    "x86" to 3,
    "x86_64" to 4,
)
val abiSplitsEnabled = providers.gradleProperty("ABI_SPLITS").map(String::toBoolean).getOrElse(false)
val abiTarget = providers.gradleProperty("ABI_TARGET").orNull?.takeIf { it.isNotBlank() }
require(abiTarget == null || (abiSplitsEnabled && abiCodes.containsKey(abiTarget))) {
    "ABI_TARGET requires ABI_SPLITS=true and a supported ABI"
}

val baseVersionCode = (rootProject.findProperty("VERSION_CODE") as String).toInt()
val releaseVersionName = rootProject.findProperty("VERSION_NAME") as String

android {
    // Kotlin package and the installed application id.
    namespace = "org.fossify.gallery.next"

    // Compose 1.13 / material3 1.5.0 declare minCompileSdk=37 with minor API level 1.
    // API 37.1 needs AGP 9.3.1, which buildSrc now carries. targetSdk stays 36.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = (rootProject.findProperty("APP_ID") as String)
        minSdk = libs.versions.app.build.minimumSDK.get().toInt()
        targetSdk = libs.versions.app.build.targetSDK.get().toInt()
        versionCode = baseVersionCode
        versionName = releaseVersionName
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            register("release") {
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
            }
        } else if (hasSigningVars()) {
            register("release") {
                keyAlias = providers.environmentVariable("SIGNING_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("SIGNING_KEY_PASSWORD").get()
                storeFile = file(providers.environmentVariable("SIGNING_STORE_FILE").get())
                storePassword = providers.environmentVariable("SIGNING_STORE_PASSWORD").get()
            }
        } else {
            logger.warn("Warning: No signing config found. Release APK will be unsigned.")
        }
    }

    buildTypes {
        debug {
            // Keeps the rewritten shell installable next to the classic app.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists() || hasSigningVars()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    splits {
        abi {
            isEnable = abiSplitsEnabled
            reset()
            include(*(abiTarget?.let { arrayOf(it) } ?: abiCodes.keys.toTypedArray()))
            isUniversalApk = abiTarget == null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.valueOf(libs.versions.app.build.javaVersion.get())
        targetCompatibility = JavaVersion.valueOf(libs.versions.app.build.javaVersion.get())
    }

    buildFeatures {
        compose = true
    }

    dependenciesInfo {
        includeInApk = false
    }

    packaging {
        resources {
            excludes += "META-INF/library_release.kotlin_module"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(libs.versions.app.build.kotlinJVMTarget.get()))
    }
}

if (abiSplitsEnabled) {
    androidComponents {
        onVariants(selector().withBuildType("release")) { variant ->
            variant.outputs.forEach { output ->
                val abi = output.filters.find {
                    it.filterType == FilterConfiguration.FilterType.ABI
                }?.identifier
                val versionCode = baseVersionCode + (abiCodes[abi] ?: 0)
                val abiSuffix = abi?.let { "-$it" }.orEmpty()
                val unsignedSuffix =
                    if (output.outputFileName.get().endsWith("-unsigned.apk")) "-unsigned" else ""
                output.versionCode.set(versionCode)
                output.outputFileName.set(
                    "gallery-next-$versionCode${abiSuffix}-release$unsignedSuffix.apk",
                )
            }
        }
    }
}

// AGP 9.3.1's produce*ComposeMapping asks for compose-group-mapping:2.2.10, which
 // was never published. Force the Kotlin version already used by this project.
configurations.configureEach {
    resolutionStrategy.force("org.jetbrains.kotlin:compose-group-mapping:2.3.10")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.print)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.vectordrawable.animated)
    implementation(libs.fluentui)
    // FluentTheme reads AliasTokens/ThemeMode through LiveData.observeAsState; the AAR does not
    // declare runtime-livedata transitively, so it must be added explicitly.
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.biometric)
    implementation(libs.material.kolor)
    implementation(libs.android.gif.drawable)
    implementation(libs.apng)
    implementation(libs.awebp)
    implementation(libs.avif)
    implementation(libs.androidsvg.aar)
    implementation(libs.jxl.coder)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
