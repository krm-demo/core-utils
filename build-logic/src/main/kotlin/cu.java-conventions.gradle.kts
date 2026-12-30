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

// the JDK API that JavaDoc links to: javadoc fetches its element-list and fails when it can't (no internet, a proxy
// that the javadoc process does not know). So only CI links to it by default (CI=true, set by GitHub Actions);
// -Pcu.javadoc.jdkLink=<url> links to it locally too, -Pcu.javadoc.jdkLink= (empty) leaves the links out in CI.
val jdkLink = providers.gradleProperty("cu.javadoc.jdkLink")
    .getOrElse(if (providers.environmentVariable("CI").getOrElse("") == "true")
        "https://docs.oracle.com/en/java/javase/$minimalJavaRelease/docs/api/" else "")
tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
    (options as StandardJavadocDocletOptions).apply {
        addStringOption("Xdoclint:none", "-quiet")
        if (jdkLink.isNotBlank()) {
            links(jdkLink)
        }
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

// -Pcu.tests.reused (or CU_TESTS_REUSED=true): the internal release takes the results of the green CI build of its
// commit (build/test-results, build/jacoco) instead of running the same tests again (#132). Every test task is
// skipped and keeps those files, so the test and coverage reports of the docs are made from them. The release sets
// the variable for its whole job: every Gradle call there builds the docs (the JavaDoc jar includes them), and one
// call without it ran all tests again (21.54.1: 17 of its 18 minutes).
val testsReused = providers.gradleProperty("cu.tests.reused").isPresent ||
    providers.environmentVariable("CU_TESTS_REUSED").orNull == "true"
tasks.withType<Test>().configureEach {
    val reused = testsReused   // a plain Boolean in the lambda: the configuration cache keeps no script object
    onlyIf("the results come from the green CI build of this commit (-Pcu.tests.reused)") { !reused }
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
        xml.required = true       // what our reports and the badges read
        html.required = false     // JaCoCo's own HTML is replaced by ours (coverageReport)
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
//       tests/index.html      the test report: one page, no JavaScript (org.krmdemo.badges.report, cu-reports)
//       coverage/index.html   the coverage report with every source: one page, no JavaScript (the same)
//       badges/tests.json, badges/coverage.json   shields.io endpoints of the README badges (cu-reports)
//       badges/demo.json      the number of demo tests (@Tag("demo")), for the card of the module on the landing page
//       index.html, test-report/  JavaDoc and the test report it links to, as in a release (cu.javadoc-conventions);
//       apidocs/              its old address, a redirect

val badgesTool = configurations.create("badgesTool") {
    isCanBeConsumed = false
}
dependencies {
    badgesTool(project(":cu-reports"))
}

// the HTML reports of Gradle are replaced by ours; the XML stays (the badges and the os-matrix page read it)
tasks.withType<Test>().configureEach {
    reports.html.required = false
}

// the Open Test Reporting XML of every test task with the files its tests published (pictures, sources), next to the
// page that links them: build/reports/cu-tests/runs/<task>/ (GitHub Pages: main/<module>/tests/runs/<task>/)
val testReportRuns = tasks.register<Sync>("testReportRuns") {
    description = "Copies the Open Test Reporting XML of the test tasks, with their files, into build/reports/cu-tests/runs"
    group = "verification"
    dependsOn(tasks.withType<Test>())
    from(layout.buildDirectory.dir("test-results/open-xml"))
    into(layout.buildDirectory.dir("reports/cu-tests/runs"))
}

val testReport = tasks.register<JavaExec>("testReport") {
    description = "The Open Test Reporting XML of all test tasks as one page: build/reports/cu-tests/index.html"
    group = "verification"
    dependsOn(testReportRuns)
    val html = layout.buildDirectory.file("reports/cu-tests/index.html")
    val openTestXmlFiles = fileTree(layout.buildDirectory.dir("reports/cu-tests/runs")) {
        include("*/open-test-report*.xml")
    }
    val title = "${project.name} tests"
    inputs.files(openTestXmlFiles)
    outputs.file(html)
    outputs.file(layout.buildDirectory.file("reports/cu-tests/cu-tests.css"))   // the stylesheet next to the page
    classpath = badgesTool
    mainClass = "org.krmdemo.badges.report.Reports"
    // the demo pages that tests name ("demo page": gallery/index.html ...) are under main/, two levels above
    // main/<module>/tests/ (docs/tests.md)
    // --summary: the numbers on the console too (plain text here: JavaExec has no terminal)
    args("tests", html.get().asFile.path, title, "--summary", "--demo-base", "../../")
    // the runs in the order of the build: test first, then the others by name; every run on this one page, th-tool's
    // demo tests too (#288: index.html#demo shows them, with their pictures)
    argumentProviders.add(CommandLineArgumentProvider {
        val files = openTestXmlFiles.files.sortedWith(compareBy({ it.parentFile.name != "test" }, { it.parentFile.name }))
        files.map { "${it.parentFile.name}=${it.path}" }
    })
}

val coverageReport = tasks.register<JavaExec>("coverageReport") {
    description = "The JaCoCo XML report with every source as one page: build/reports/cu-coverage/index.html"
    group = "verification"
    dependsOn(tasks.jacocoTestReport)
    val html = layout.buildDirectory.file("reports/cu-coverage/index.html")
    val jacocoXml = layout.buildDirectory.file("reports/jacoco/test/jacocoTestReport.xml")
    val sources = sourceSets.main.get().allJava.srcDirs
    val title = "${project.name} coverage"
    inputs.file(jacocoXml).optional()
    inputs.files(sources)
    outputs.file(html)
    outputs.file(layout.buildDirectory.file("reports/cu-coverage/cu-coverage.css"))   // the stylesheet next to the page
    classpath = badgesTool
    mainClass = "org.krmdemo.badges.report.Reports"
    args("coverage", html.get().asFile.path, title, "--summary", jacocoXml.get().asFile.path)
    argumentProviders.add(CommandLineArgumentProvider { sources.map { it.path } })
    onlyIf("there is a JaCoCo report") { jacocoXml.get().asFile.isFile }
}

val badgeJson = tasks.register<JavaExec>("badgeJson") {
    description = "Writes the README badges of this module (tests, coverage, demo tests) as shields.io endpoints into build/badges"
    group = "verification"
    dependsOn(tasks.withType<Test>(), tasks.jacocoTestReport)
    val outDir = layout.buildDirectory.dir("badges")
    val junitXml = layout.buildDirectory.dir("test-results")   // all test tasks (searched recursively)
    val jacocoXml = layout.buildDirectory.file("reports/jacoco/test/jacocoTestReport.xml")
    val openXml = layout.buildDirectory.dir("test-results/open-xml")   // has the tags: demo.json (the demo tests)
    inputs.dir(junitXml)
    inputs.file(jacocoXml)
    outputs.dir(outDir)
    classpath = badgesTool
    mainClass = "org.krmdemo.badges.BadgeEndpoints"
    args(outDir.get().asFile.path, junitXml.get().asFile.path, jacocoXml.get().asFile.path, openXml.get().asFile.path)
}

// the header of krm-demo.org on every page of the reports: [( core-utils / <module> tests )] (site/kit/v1, AddKrmHead)
val krmKit = rootProject.layout.projectDirectory.dir("site/kit/v1")
val krmHome = "https://krm-demo.github.io/core-utils/"
// what the wordmark cannot hold, at the right end of the header: the version, and the commit when CI builds it
val krmAside = project.version.toString().let { v ->
    providers.environmentVariable("GITHUB_SHA").map { "$v · ${it.take(8)}" }.orElse(v) }
// the header names the version the page belongs to (a release or main) and links to the same page in the other
// versions (SiteLinks); releases have the reports of core-utils and th-tool only (their docs, release-internal.yml)
val krmVersion = project.version.toString()
val inReleases = project.name in setOf("core-utils", "th-tool")
val headTests = tasks.register<AddKrmHead>("headTests") {
    description = "The test report of this module with the krm-demo.org header, in build/headed/tests"
    group = "documentation"
    dependsOn(testReport)
    from = layout.buildDirectory.dir("reports/cu-tests")
    kit = krmKit
    projectName = "core-utils"
    projectHome = krmHome
    page = "${project.name} tests"
    parent = SiteLinks.parent(krmVersion)      // main/<module>/tests: the build of main is two levels up
    parentHref = if (SiteLinks.isRelease(krmVersion)) SiteLinks.parentHref(krmVersion) else "../../index.html"
    versions = SiteLinks.nav(krmVersion, if (inReleases) "${project.name}/test-report/index.html" else null,
        "${project.name}/tests/index.html")
    row = SiteLinks.row(krmVersion, project.name, "tests", "{up}")
    rowUp = "../../"                      // main/<module>/tests: the folder of main is two levels up
    aside = krmAside
    repeatedHeadings = setOf("${project.name} tests")   // the header says it already
    unpublished = "(^|/)test-results/"    // the attachments of the tests stay in the build (the CI artifact reports)
    into = layout.buildDirectory.dir("headed/tests")
}
val headCoverage = tasks.register<AddKrmHead>("headCoverage") {
    description = "The coverage report of this module with the krm-demo.org header, in build/headed/coverage"
    group = "documentation"
    dependsOn(coverageReport)
    from = layout.buildDirectory.dir("reports/cu-coverage")
    kit = krmKit
    projectName = "core-utils"
    projectHome = krmHome
    page = "${project.name} coverage"
    parent = SiteLinks.parent(krmVersion)      // main/<module>/coverage: the build of main is two levels up
    parentHref = if (SiteLinks.isRelease(krmVersion)) SiteLinks.parentHref(krmVersion) else "../../index.html"
    versions = SiteLinks.nav(krmVersion, if (inReleases) "${project.name}/coverage/index.html" else null,
        "${project.name}/coverage/index.html")
    row = SiteLinks.row(krmVersion, project.name, "coverage", "{up}")
    rowUp = "../../"                      // <version>/<module>/coverage
    aside = krmAside
    repeatedHeadings = setOf("${project.name} coverage")   // the header says it already
    into = layout.buildDirectory.dir("headed/coverage")
    // without the tests (-x test: the jobs of os-matrix, publishToMavenLocal -x test) coverageReport is skipped and
    // leaves no report; the build cache used to hide it until a change of the sources (CuGlobe, #226)
    onlyIf("there is a coverage report") { from.get().asFile.isDirectory }
}

tasks.register<Sync>("pages") {
    description = "Assembles the reports of this module for the GitHub Pages of main into build/pages"
    group = "documentation"
    from(headTests) { into("tests") }
    from(headCoverage) { into("coverage") }
    from(badgeJson) { into("badges") }
    into(layout.buildDirectory.dir("pages"))
}
