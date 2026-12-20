pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // dl.google.com is not reachable from this build network. The Aliyun Google mirror serves
        // the same artifacts, so it is listed ahead of google() (kept below as a fallback).
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven {
            url = uri("https://maven.aliyun.com/repository/public")
            content {
                includeGroup("com.microsoft.fluentui")
                // Fluent still declares kotlin-stdlib-jdk7/jdk8 1.8.x transitively.
                includeModule("org.jetbrains.kotlin", "kotlin-stdlib-jdk7")
                includeModule("org.jetbrains.kotlin", "kotlin-stdlib-jdk8")
            }
        }
        mavenCentral()
        google()
        maven { setUrl("https://www.jitpack.io") }
        mavenLocal()
    }
}

rootProject.name = "Gallery"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
include(":next")
