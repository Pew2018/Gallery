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
        // dl.google.com is not reachable from the local build network, so local builds try
        // the Aliyun mirrors ahead of google() (kept below as a fallback). GitHub-hosted CI
        // reaches the official repositories directly, and a mirror 502 there aborts Gradle
        // instead of falling through, so the mirrors are skipped when running on CI.
        if (System.getenv("CI").isNullOrBlank()) {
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
