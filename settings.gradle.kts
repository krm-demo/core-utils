pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "core-utils-build"

include(
    "core-utils",          // the library published to Maven Central
    "th-tool",             // command-line tool built on core-utils and Thymeleaf
)
