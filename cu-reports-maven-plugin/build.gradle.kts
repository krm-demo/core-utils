// The Maven plugin of our reports (io.github.krm-demo:cu-reports-maven-plugin, goals cu-reports:tests and
// cu-reports:coverage): the test and coverage reports of any Maven project as single HTML pages without JavaScript,
// from the XML that Surefire, Failsafe and JaCoCo already write. The pages are written by core-utils-badges (JDK only)
// inside the Maven JVM.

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

description = "Maven plugin of the core-utils reports: tests and JaCoCo coverage as single HTML pages without JavaScript, from the XML a build already writes"

mavenPlugin {
    name = "cu-reports-maven-plugin"
    goalPrefix = "cu-reports"
}

dependencies {
    implementation(project(":core-utils-badges"))
    // provided by Maven at run time: not in the POM of the plugin
    compileOnly(libs.maven.plugin.api)
    compileOnly(libs.maven.plugin.annotations)
    testImplementation(libs.maven.plugin.api)
    testCompileOnly(libs.maven.plugin.annotations)
}

tasks.named("generateMavenPluginDescriptor") {
    dependsOn(":core-utils-badges:classes")
}

publishing.publications.withType<MavenPublication>().configureEach {
    pom.packaging = "maven-plugin"
}

val testRepo = rootProject.layout.buildDirectory.dir("test-repo")
val publishForTests = tasks.register("publishForTests") {
    description = "Publishes this plugin and core-utils-badges into build/test-repo for the tests with mvn"
    dependsOn(":cu-reports-maven-plugin:publishAllPublicationsToTestRepoRepository",
        ":core-utils-badges:publishAllPublicationsToTestRepoRepository")
}
tasks.test {
    dependsOn(publishForTests)
    val repo = testRepo.map { it.asFile.path }
    // build/test-m2, or the Gradle property cu.test.m2 (CI: kept between runs, see th-tool-maven-plugin)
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
