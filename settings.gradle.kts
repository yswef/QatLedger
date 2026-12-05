pluginManagement {
    repositories {
        // google() أولاً لأن AGP يجلب تبعياته (androidx.databinding…) من هناك
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "QatLedger"
include(":app")
