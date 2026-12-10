import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

import org.gradle.plugin.compatibility.compatibility   // the declaration of compatibility of plugin-publish 2.1+

// The Gradle plugin of th-tool (id "io.github.krm-demo.th-tool"): any command line of th-tool as a task, the example
// pages of th-tool (runtime-info, build-info) and directories of templates processed in a build.
// th-tool runs in a separate JVM, so the classpath of the build gets nothing but this small plugin.
//
// Published like the other modules (GitHub Packages, Maven Central: the jar and the plugin marker
// io.github.krm-demo.th-tool:io.github.krm-demo.th-tool.gradle.plugin), and by release-public to the
// Gradle Plugin Portal (./gradlew :th-tool-gradle-plugin:publishPlugins), where
//     plugins { id("io.github.krm-demo.th-tool") version "<version>" }      // + repositories { mavenCentral() }
// finds it with no repository to declare.

plugins {
    `java-gradle-plugin`              // before the conventions: they leave the publications to it
    id("cu.library-conventions")
    alias(libs.plugins.plugin.publish)
}

description = "Gradle plugin of th-tool: any command line of th-tool as a task, templates processed in a build, single-page JaCoCo coverage, build-info and runtime-info pages"

gradlePlugin {
    website = "https://github.com/krm-demo/core-utils/blob/main/docs/th-tool-everywhere.md"
    vcsUrl = "https://github.com/krm-demo/core-utils"
    plugins {
        create("thTool") {
            id = "io.github.krm-demo.th-tool"
            implementationClass = "org.krmdemo.thtool.gradle.ThToolPlugin"
            displayName = "th-tool: Thymeleaf templates and expressions in a Gradle build"
            description = project.description
            tags = listOf("thymeleaf", "templates", "markdown", "documentation", "readme", "latex", "svg")
            // every TestKit test runs with --configuration-cache
            compatibility { features { configurationCache = true } }
        }
    }
}

// th-tool itself (its jar and runtime classpath) for the tests that run it: the tests give it to the plugin
// as the classpath of the configuration "thTool", so they need no th-tool on Maven Central
val thToolUnderTest: Configuration = configurations.create("thToolUnderTest") {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}

dependencies {
    thToolUnderTest(project(":th-tool"))
    testImplementation(gradleTestKit())
    testImplementation(project(":th-tool"))     // ThToolExamples: every example of the help, run through the plugin
}

// th-tool of this build in build/test-repo, for the test that resolves it as a user's build does
val publishForTests = tasks.register("publishForTests") {
    description = "Publishes th-tool with its modules into build/test-repo for the tests"
    dependsOn(listOf(":th-tool", ":core-utils", ":core-utils-badges", ":core-utils-index")
        .map { "$it:publishAllPublicationsToTestRepoRepository" })
}

tasks.withType<Test>().configureEach {
    dependsOn(publishForTests)
    val testRepo = rootProject.layout.buildDirectory.dir("test-repo").get().asFile.path
    val pluginVersion = project.version.toString()
    systemProperty("test-repo", testRepo)
    systemProperty("plugin-version", pluginVersion)
    val thToolClasspath: FileCollection = thToolUnderTest
    inputs.files(thToolClasspath).withPropertyName("thToolClasspath").withNormalizer(ClasspathNormalizer::class)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Dth-tool.classpath=" + thToolClasspath.asPath)
    })
}

// the plugin runs in the Gradle daemon of TestKit: its tests give it the JaCoCo agent of the test JVM, writing
// build/jacoco/testkit.exec, which the coverage of this module adds to that of the test JVM
tasks.jacocoTestReport {
    executionData.from(layout.buildDirectory.file("jacoco/testkit.exec"))
}
tasks.test {
    val testkitExec = layout.buildDirectory.file("jacoco/testkit.exec")
    doFirst { testkitExec.get().asFile.delete() }   // the agent appends: start every run from nothing
    // the daemons of TestKit write the file when they exit, which can be after the tests: wait for them (they
    // stop when idle, see the tests), so that jacocoTestReport reads a whole file; SIGTERM if one hangs on
    val execPath = testkitExec.get().asFile.absolutePath.replace('\\', '/')
    doLast {
        val daemons = ProcessHandle.allProcesses().filter { it.info().commandLine().orElse("").contains(execPath) }.toList()
        for (daemon in daemons) {
            try {
                daemon.onExit().get(60, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                daemon.destroy()
                daemon.onExit().get(30, TimeUnit.SECONDS)
            }
        }
    }
}

// a corporate mirror instead of Maven Central for the sample builds of the tests (-Pcu.repo.url, see settings.gradle.kts)
tasks.withType<Test>().configureEach {
    systemProperty("cu.repo.url", providers.gradleProperty("cu.repo.url").getOrElse(""))
}
