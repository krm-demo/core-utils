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
    "core-utils-javadoc",  // JavaDoc taglets {@cu.src}, {@cu.tested}, {@cu.img}, {@cu.latex}, {@cu.dot}
    "core-utils-index",    // @CU + annotation processor: the utility classes behind the template variable "cu"
    "th-tool",             // command-line tool built on core-utils and Thymeleaf
    "th-tool-gradle-plugin", // th-tool in a Gradle build (Gradle Plugin Portal, id io.github.krm-demo.th-tool)
    "th-tool-maven-plugin",  // th-tool in a Maven build (Maven Central, goals th-tool:run, :process, :process-dir)
    "cu-reports-gradle-plugin", // our test and coverage reports in any Gradle build (id io.github.krm-demo.cu-reports)
    "cu-reports-maven-plugin",  // the same in any Maven build (goals cu-reports:tests, cu-reports:coverage)
)
