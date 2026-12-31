// Repositories, versions and optional modules can be changed without editing a file: put the properties below into
// ~/.gradle/gradle.properties (all builds on this machine) or pass them as -P<name>=<value>. On a corporate laptop
// (an Artifactory mirror, no direct access to Maven Central) see docs/corporate-laptop.md.
//
// A local build is the light one by default, a CI build (the variable CI=true, set by GitHub Actions) the full one:
// locally the plugins, th-tool-python, th-tool-node and the SBOMs are left out and JavaDoc does not link to docs.oracle.com;
// a property given here wins.
//
//   cu.repo.url=<url>        one Maven repository (an Artifactory "virtual" one) instead of Maven Central and the
//                            Gradle Plugin Portal, for this build, build-logic and the TestKit tests of the plugins;
//                            with cu.repo.username and cu.repo.password when it asks for a login
//   cu.plugins=true|false    the four modules of Gradle and Maven plugins (and their tests, which run
//                            Gradle TestKit and a real mvn): they need com.gradle.plugin-publish,
//                            org.gradlex.maven-plugin-development and the Maven API, which a mirror may lack
//   cu.python=true|false     th-tool-python, the Python package of th-tool, and its tests (pytest in build/venv, against
//                            th-tool on the JVM): they need Python 3.9+ and PyPI; -Pcu.python.cmd=<python> picks it
//   cu.node=true|false       th-tool-node, the npm package of th-tool, and its tests (node --test against th-tool on
//                            the JVM, the package packed and installed in build/npm-test): they need Node.js 18+ and
//                            npm, no registry; -Pcu.node.cmd=<node> picks it
//   cu.mcp=true|false        the official MCP Java SDK and the test of th-tool mcp through it (th-tool/src/test-mcp):
//                            a rare artifact, which a mirror may have only in an older version (th-tool/build.gradle.kts)
//   cu.sbom=true|false       the CycloneDX SBOM of every library (<artifact>-<version>-cyclonedx.json/.xml): its plugin
//                            org.cyclonedx.bom is on the Gradle Plugin Portal only, which a mirror may lack (build-logic)
//   cu.version.<name>=<v>    another version of a library or plugin of gradle/libs.versions.toml, like
//                            cu.version.jackson=3.0.0, when the mirror has not got the newest one yet
//   cu.javadoc.jdkLink=<url> the JDK API that JavaDoc links to and fetches (CI: docs.oracle.com); empty: no links

pluginManagement {
    includeBuild("build-logic")
    repositories {
        val repoUrl = providers.gradleProperty("cu.repo.url").orNull
        if (repoUrl.isNullOrBlank()) {
            gradlePluginPortal()
            mavenCentral()
        } else {
            maven {
                name = "cuRepo"
                url = uri(repoUrl)
                val user = providers.gradleProperty("cu.repo.username").orNull
                if (user != null) {
                    credentials {
                        username = user
                        password = providers.gradleProperty("cu.repo.password").orNull
                    }
                }
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        val repoUrl = providers.gradleProperty("cu.repo.url").orNull
        if (repoUrl.isNullOrBlank()) {
            mavenCentral()
        } else {
            maven {
                name = "cuRepo"
                url = uri(repoUrl)
                val user = providers.gradleProperty("cu.repo.username").orNull
                if (user != null) {
                    credentials {
                        username = user
                        password = providers.gradleProperty("cu.repo.password").orNull
                    }
                }
            }
        }
    }
    // gradle/libs.versions.toml (Gradle imports it by itself), with any version replaced by a property cu.version.<name>
    versionCatalogs {
        create("libs") {
            providers.gradlePropertiesPrefixedBy("cu.version.").get().forEach { (key, value) ->
                version(key.removePrefix("cu.version."), value)
            }
        }
    }
}

rootProject.name = "core-utils-build"

include(
    "core-utils",          // the library published to Maven Central
    "cu-reports",          // the test and coverage reports, and badges from build results (versions, tests, coverage)
    "core-utils-javadoc",  // JavaDoc taglets {@cu.src}, {@cu.tested}, {@cu.img}, {@cu.latex}, {@cu.dot}
    "core-utils-index",    // @CU + annotation processor: the utility classes behind the template variable "cu"
    "th-tool",             // command-line tool built on core-utils and Thymeleaf
    "db-tool",             // runs SQL on any JDBC database, shows the result as a table, HTML and SVG (#301)
    "pg-tool",             // db-tool with the PostgreSQL driver alone, for a native binary (#322)
)
// only in CI (and so in the releases) by default; -Pcu.plugins=true adds them locally, -Pcu.plugins=false leaves them out
val onCi = providers.environmentVariable("CI").getOrElse("") == "true"
if (providers.gradleProperty("cu.plugins").getOrElse(onCi.toString()) != "false") {
    include(
        "th-tool-gradle-plugin", // th-tool in a Gradle build (Gradle Plugin Portal, id io.github.krm-demo.th-tool)
        "th-tool-maven-plugin",  // th-tool in a Maven build (Maven Central, goals th-tool:run, :process, :process-dir)
        "cu-reports-gradle-plugin", // our test and coverage reports in any Gradle build (id io.github.krm-demo.cu-reports)
        "cu-reports-maven-plugin",  // the same in any Maven build (goals cu-reports:tests, cu-reports:coverage)
    )
}
// th-tool (and pg-tool, #322) from Python (source only, tested on the JVM; pypi-native publishes th-tool): like the plugins,
// only in CI by default
if (providers.gradleProperty("cu.python").getOrElse(onCi.toString()) != "false") {
    include("th-tool-python")
    include("pg-tool-python")
}
// th-tool (and pg-tool) from Node.js (source only, tested on the JVM; npm-native publishes th-tool): only in CI by default
if (providers.gradleProperty("cu.node").getOrElse(onCi.toString()) != "false") {
    include("th-tool-node")
    include("pg-tool-node")
}
