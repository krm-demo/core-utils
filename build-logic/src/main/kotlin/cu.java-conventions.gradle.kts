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

// every test task (the unit tests and others, like the integration tests of th-tool)
tasks.withType<Test>().configureEach {
    // the reports of JUnit "Open Test Reporting" (XML), used for the test-report pages: one directory per task
    systemProperty("junit.platform.reporting.open.xml.enabled", "true")
    systemProperty("junit.platform.reporting.output.dir",
        layout.buildDirectory.dir("test-results/open-xml/$name").get().asFile.path)
    jvmArgs("-XX:+EnableDynamicAgentLoading", "-Xshare:off")
    // ByteBuddy (under Mockito and AssertJ) still touches sun.misc.Unsafe, and Java 23+ warns about it (JEP 471);
    // the flag allows it quietly. Older JVMs don't know the flag, so it is only passed to Java 23 and newer.
    if (JavaVersion.current() >= JavaVersion.VERSION_23) {
        jvmArgs("--sun-misc-unsafe-memory-access=allow")
    }
    // -PignoreTestFailures: main-pages.yml publishes the reports (and a red badge) of a failing build too
    ignoreFailures = providers.gradleProperty("ignoreTestFailures").isPresent
}

tasks.test {
    useJUnitPlatform()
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
    // the coverage of all test tasks that ran (a missing *.exec file is ignored)
    executionData(fileTree(layout.buildDirectory.dir("jacoco")) { include("*.exec") })
    mustRunAfter(tasks.withType<Test>())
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
    // in GitHub Actions: the commit and the workflow run that built the jar (and the native binaries of th-tool)
    buildCommit = providers.environmentVariable("GITHUB_SHA")
    buildUrl = providers.environmentVariable("GITHUB_SERVER_URL")
        .zip(providers.environmentVariable("GITHUB_REPOSITORY")) { server, repo -> "$server/$repo" }
        .zip(providers.environmentVariable("GITHUB_RUN_ID")) { repoUrl, runId -> "$repoUrl/actions/runs/$runId" }
    outputDir = layout.buildDirectory.dir("generated/build-info")
}
sourceSets.main {
    resources.srcDir(generateBuildInfo)
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

// ---------------------------------------------------------------------------------------------------------------
// Reports of the latest build for the GitHub Pages of main (see .github/workflows/main-pages.yml):
//   ./gradlew pages  ->  <module>/build/pages/
//       tests/index.html      the Open Test Reporting XML of JUnit as HTML
//       coverage/index.html   the JaCoCo report
//       badges/tests.json, badges/coverage.json   shields.io endpoints of the README badges (core-utils-badges)
//       apidocs/              JavaDoc (modules with the cu.javadoc-conventions plugin)

val openTestCli = configurations.create("openTestCli") {
    isCanBeConsumed = false
}
val badgesTool = configurations.create("badgesTool") {
    isCanBeConsumed = false
}
dependencies {
    openTestCli(lib("open-test-reporting-cli"))
    badgesTool(project(":core-utils-badges"))
}

val openTestHtml = tasks.register<JavaExec>("openTestHtml") {
    description = "Turns the Open Test Reporting XML of all test tasks into build/reports/open-test/index.html"
    group = "verification"
    dependsOn(tasks.withType<Test>())
    val html = layout.buildDirectory.file("reports/open-test/index.html")
    val openTestXmlFiles = fileTree(layout.buildDirectory.dir("test-results/open-xml")) {
        include("*/open-test-report*.xml")
        exclude("demoTest/**")            // th-tool's demo tests have a report of their own, next to their pictures
    }
    inputs.files(openTestXmlFiles)
    outputs.file(html)
    classpath = openTestCli
    mainClass = "org.opentest4j.reporting.cli.ReportingCli"
    args("html-report", "--output", html.get().asFile.path)
    argumentProviders.add(CommandLineArgumentProvider { openTestXmlFiles.files.map { it.path }.sorted() })
}

val badgeJson = tasks.register<JavaExec>("badgeJson") {
    description = "Writes the README badges of this module (tests, coverage) as shields.io endpoints into build/badges"
    group = "verification"
    dependsOn(tasks.withType<Test>(), tasks.jacocoTestReport)
    val outDir = layout.buildDirectory.dir("badges")
    val junitXml = layout.buildDirectory.dir("test-results")   // all test tasks (searched recursively)
    val jacocoXml = layout.buildDirectory.file("reports/jacoco/test/jacocoTestReport.xml")
    inputs.dir(junitXml)
    inputs.file(jacocoXml)
    outputs.dir(outDir)
    classpath = badgesTool
    mainClass = "org.krmdemo.badges.BadgeEndpoints"
    args(outDir.get().asFile.path, junitXml.get().asFile.path, jacocoXml.get().asFile.path)
}

// the header of krm-demo.org on every page of the reports: [( core-utils / <module> tests )] (site/kit/v1, AddKrmHead)
val krmKit = rootProject.layout.projectDirectory.dir("site/kit/v1")
val krmHome = "https://krm-demo.github.io/core-utils/"
// what the wordmark cannot hold, at the right end of the header: the version, and the commit when CI builds it
val krmAside = project.version.toString().let { v ->
    providers.environmentVariable("GITHUB_SHA").map { "$v · ${it.take(8)}" }.orElse(v) }
val headTests = tasks.register<AddKrmHead>("headTests") {
    description = "The test report of this module with the krm-demo.org header, in build/headed/tests"
    group = "documentation"
    dependsOn(openTestHtml)
    from = layout.buildDirectory.dir("reports/open-test")
    kit = krmKit
    projectName = "core-utils"
    projectHome = krmHome
    page = "${project.name} tests"
    aside = krmAside
    into = layout.buildDirectory.dir("headed/tests")
}
val headCoverage = tasks.register<AddKrmHead>("headCoverage") {
    description = "The coverage report of this module with the krm-demo.org header, in build/headed/coverage"
    group = "documentation"
    dependsOn(tasks.jacocoTestReport)
    from = layout.buildDirectory.dir("reports/jacoco/test/html")
    kit = krmKit
    projectName = "core-utils"
    projectHome = krmHome
    page = "${project.name} coverage"
    aside = krmAside
    repeatedHeadings = setOf(project.name)   // JaCoCo's start page: <h1>th-tool</h1>
    into = layout.buildDirectory.dir("headed/coverage")
}

tasks.register<Sync>("pages") {
    description = "Assembles the reports of this module for the GitHub Pages of main into build/pages"
    group = "documentation"
    from(headTests) { into("tests") }
    from(headCoverage) { into("coverage") }
    from(badgeJson) { into("badges") }
    into(layout.buildDirectory.dir("pages"))
}
