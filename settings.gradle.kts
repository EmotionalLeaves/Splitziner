pluginManagement {
    repositories {
        google()
        if (System.getenv("CI") != null) maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // On CI, Google's mirror of Maven Central first: Central itself often answers GitHub's shared runners with
        // "429 Too Many Requests". Locally the usual order keeps offline builds working from the existing cache.
        if (System.getenv("CI") != null) maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "Lumen"
include(":app")
