import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // AGP is already on the build classpath through buildSrc, so it is applied by id here.
    id("com.android.application")
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "org.fossify.gallery.next"

    // Compose 1.13 / material3 1.5.0 declare minCompileSdk=37 with minor API level 1.
    // API 37.1 needs AGP 9.3.1, which buildSrc now carries. targetSdk stays 36.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "org.fossify.gallery.next"
        minSdk = libs.versions.app.build.minimumSDK.get().toInt()
        targetSdk = libs.versions.app.build.targetSDK.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            // Keeps the rewritten shell installable next to the classic app.
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.valueOf(libs.versions.app.build.javaVersion.get())
        targetCompatibility = JavaVersion.valueOf(libs.versions.app.build.javaVersion.get())
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(libs.versions.app.build.kotlinJVMTarget.get()))
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
