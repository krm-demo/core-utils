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
    "core-utils-badges",   // badges from build results: versions, tests, coverage
    "core-utils-javadoc",  // JavaDoc taglets {@cu.src}, {@cu.tested}, {@cu.img}, {@cu.tex}, {@cu.dot}
    "core-utils-index",    // @CuUtility + annotation processor: the utility classes behind the template variable "cu"
    "th-tool",             // command-line tool built on core-utils and Thymeleaf
)
