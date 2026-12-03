// Common setup of every Java module: Java 21 bytecode, JUnit 6 tests, JaCoCo coverage, build information.

plugins {
    java
    jacoco
}

val libs = the<VersionCatalogsExtension>().named("libs")
fun lib(alias: String) = libs.findLibrary(alias).get()

// the oldest Java the libraries run on (named apart from GenerateBuildInfo.minimalJavaVersion, which it sets)
val minimalJavaRelease = 21

tasks.withType<JavaCompile>().configureEach {
    options.release = minimalJavaRelease
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all,-serial,-processing,-this-escape"))
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
    (options as StandardJavadocDocletOptions).apply {
        addStringOption("Xdoclint:none", "-quiet")
        links("https://docs.oracle.com/en/java/javase/21/docs/api/")
    }
}

dependencies {
    testImplementation(platform(lib("junit-bom")))
    testImplementation(lib("junit-jupiter"))
    testImplementation(lib("assertj"))
    testImplementation(lib("mockito-junit"))
    testRuntimeOnly(lib("junit-platform-launcher"))
    testRuntimeOnly(lib("junit-platform-reporting"))
}

tasks.test {
    useJUnitPlatform()
    // the reports of JUnit "Open Test Reporting" (XML), used for badges and the test-report pages
    systemProperty("junit.platform.reporting.open.xml.enabled", "true")
    systemProperty("junit.platform.reporting.output.dir", layout.buildDirectory.dir("test-results/open-xml").get().asFile.path)
    jvmArgs("-XX:+EnableDynamicAgentLoading", "-Xshare:off")
    finalizedBy(tasks.jacocoTestReport)
}

// every test task (also integration tests) shows the whole failure in the build log
tasks.withType<Test>().configureEach {
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

jacoco {
    toolVersion = libs.findVersion("jacoco").get().requiredVersion
}

tasks.jacocoTestReport {
    reports {
        xml.required = true
        html.required = true
    }
}

// Build information, read at runtime by org.krmdemo.core.buildinfo.MavenBuildInfo
val generateBuildInfo = tasks.register<GenerateBuildInfo>("generateBuildInfo") {
    projectGroup = provider { project.group.toString() }
    projectArtifact = project.name
    projectVersion = provider { project.version.toString() }
    minimalJavaVersion = "$minimalJavaRelease"
    outputDir = layout.buildDirectory.dir("generated/build-info")
}
sourceSets.main {
    resources.srcDir(generateBuildInfo)
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
