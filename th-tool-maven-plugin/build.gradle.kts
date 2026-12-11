// The Maven plugin of th-tool (io.github.krm-demo:th-tool-maven-plugin, goal prefix "th-tool"): any command line of
// th-tool (goal "run"), templates (goal "process") and directories of templates (goal "process-dir") in a Maven build.
// th-tool runs in a separate JVM in the directory of the Maven module, with the jars of this plugin's dependencies.
//
// Built by Gradle: org.gradlex.maven-plugin-development writes META-INF/maven/plugin.xml from the annotations
// (@Mojo, @Parameter). Published to Maven Central with the other modules; Maven finds it there with no repository.

// The plugin maven-plugin-development brings libraries with known vulnerabilities onto the build classpath (aircompressor,
// plexus-utils, jsoup, commons-lang3): build time only, never in our POM, but lifted to fixed versions
// (see "Build time only" in gradle/libs.versions.toml)
buildscript {
    dependencies {
        constraints {
            classpath(libs.aircompressor)
            classpath(libs.plexus.utils)
            classpath(libs.jsoup)
            classpath(libs.commons.lang3)
        }
    }
}

plugins {
    id("cu.library-conventions")
    alias(libs.plugins.maven.plugin.development)
}

description = "Maven plugin of th-tool: any command line of th-tool, templates and directories of templates processed in a Maven build"

mavenPlugin {
    name = "th-tool-maven-plugin"
    goalPrefix = "th-tool"
}

dependencies {
    implementation(project(":th-tool"))
    // provided by Maven at run time: not in the POM of the plugin
    compileOnly(libs.maven.plugin.api)
    compileOnly(libs.maven.core)
    compileOnly(libs.maven.plugin.annotations)
    testImplementation(libs.maven.plugin.api)
    testCompileOnly(libs.maven.plugin.annotations)
    testImplementation(project(":th-tool"))     // ThToolExamples: every example of the help, run through the plugin
}

// the descriptor generator scans the classes and resources of the modules this plugin depends on
tasks.named("generateMavenPluginDescriptor") {
    dependsOn(listOf(":th-tool", ":core-utils", ":core-utils-badges", ":core-utils-index").map { "$it:classes" })
}

publishing.publications.withType<MavenPublication>().configureEach {
    pom.packaging = "maven-plugin"
}

// The tests run a real "mvn" (when it is on the PATH) with this plugin and th-tool from build/test-repo
val testRepo = rootProject.layout.buildDirectory.dir("test-repo")
val publishForTests = tasks.register("publishForTests") {
    description = "Publishes this plugin and th-tool with its modules into build/test-repo for the tests with mvn"
    dependsOn(":th-tool-maven-plugin:publishAllPublicationsToTestRepoRepository",
        ":th-tool:publishAllPublicationsToTestRepoRepository",
        ":core-utils:publishAllPublicationsToTestRepoRepository",
        ":core-utils-badges:publishAllPublicationsToTestRepoRepository",
        ":core-utils-index:publishAllPublicationsToTestRepoRepository")
}
tasks.test {
    dependsOn(publishForTests)
    val repo = testRepo.map { it.asFile.path }
    // the local repository of the tests with mvn: build/test-m2, or the Gradle property cu.test.m2 (CI: a directory
    // kept between runs by actions/cache, so the tests do not download Maven's plugins from Maven Central every time)
    val mavenLocal = providers.gradleProperty("cu.test.m2")
        .orElse(layout.buildDirectory.dir("test-m2").map { it.asFile.path })
    val pluginVersion = project.version.toString()
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Dtest-repo=" + repo.get(), "-Dtest-m2=" + mavenLocal.get(), "-Dplugin-version=" + pluginVersion)
    })
}

// the plugin runs in the Maven JVM of the tests with mvn: they give it the JaCoCo agent of the test JVM, writing
// build/jacoco/mvn.exec, which the coverage of this module adds to that of the test JVM
tasks.jacocoTestReport {
    executionData.from(layout.buildDirectory.file("jacoco/mvn.exec"))
}
tasks.test {
    val mvnExec = layout.buildDirectory.file("jacoco/mvn.exec")
    doFirst { mvnExec.get().asFile.delete() }   // the agent appends: start every run from nothing
}
