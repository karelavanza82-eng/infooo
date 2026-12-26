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
rootProject.name = "Hoisly Launcher"
include(":app", ":keyboard", ":glasmio-core", ":glasmio-glass", ":glasmio-icons", ":glasmio-ui", ":glasmio-scaffold", ":vitro")
