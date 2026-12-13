pluginManagement {
    repositories {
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

rootProject.name = "RetroPlayBrowser"
include(":app")
include(":core:model")
include(":core:detector")
include(":engine:html5")
include(":engine:ruffle")
include(":engine:air")
