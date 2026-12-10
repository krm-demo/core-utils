import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

import org.gradle.plugin.compatibility.compatibility   // the declaration of compatibility of plugin-publish 2.1+

// The Gradle plugin of our reports (id "io.github.krm-demo.cu-reports"): the test and coverage reports of any
// project as single HTML pages without JavaScript, the same pages as on https://krm-demo.github.io/core-utils/main/.
// It reads the ordinary JUnit XML of the Test tasks and the XML report of JaCoCo, so a project configures nothing.
// The pages are written by core-utils-badges (JDK only), inside the Gradle JVM: no other JVM, no download.
//
// Published like the other modules (GitHub Packages, Maven Central: the jar and the plugin marker), and by
// release-public to the Gradle Plugin Portal (./gradlew :cu-reports-gradle-plugin:publishPlugins), where
//     plugins { id("io.github.krm-demo.cu-reports") version "<version>" }
// finds it with no repository to declare.

plugins {
    `java-gradle-plugin`              // before the conventions: they leave the publications to it
    id("cu.library-conventions")
    alias(libs.plugins.plugin.publish)
}

description = "Gradle plugin of the core-utils reports: tests and JaCoCo coverage as single HTML pages without JavaScript, from the XML a build already writes"

gradlePlugin {
    website = "https://github.com/krm-demo/core-utils/tree/main/cu-reports-gradle-plugin"
    vcsUrl = "https://github.com/krm-demo/core-utils"
    plugins {
        create("cuReports") {
            id = "io.github.krm-demo.cu-reports"
            implementationClass = "org.krmdemo.badges.gradle.CuReportsPlugin"
            displayName = "cu-reports: test and coverage reports as single HTML pages without JavaScript"
            description = project.description
            tags = listOf("test", "report", "junit", "jacoco", "coverage", "html")
            // every TestKit test runs with --configuration-cache
            compatibility { features { configurationCache = true } }
        }
    }
}

dependencies {
    implementation(project(":core-utils-badges"))
    testImplementation(gradleTestKit())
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
    // the JUnit of the sample builds: the one of this build (gradle/libs.versions.toml, or -Pcu.version.junit)
    systemProperty("junit.version", libs.versions.junit.get())
}
