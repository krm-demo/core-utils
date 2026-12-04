plugins {
    id("cu.library-conventions")
    id("cu.javadoc-conventions")
    application
}

description = "Command-line tool and Java API that renders Thymeleaf templates (Markdown, HTML, any text), single files or whole directories, with JSON and properties files as variables"

application {
    mainClass = "org.krmdemo.thtool.ThymeleafTool"
}

// "Main-Class" lets JBang run the published jar by its coordinates:  jbang io.github.krm-demo:th-tool:<version> ...
tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get())
    }
}

dependencies {
    implementation(project(":core-utils"))
    implementation(project(":core-utils-badges"))
    // the index of utility classes behind the template variable "cu" (and @CU for the test utilities)
    implementation(project(":core-utils-index"))
    testAnnotationProcessor(project(":core-utils-index"))
    implementation(platform(libs.jackson.bom))
    implementation(libs.jackson.databind)
    implementation(libs.jackson.xml)
    implementation(libs.commons.lang3)
    implementation(libs.commons.text)
    implementation(libs.picocli)
    implementation(libs.thymeleaf)
    implementation(libs.flexmark)
    implementation(libs.flexmark.tables)
    implementation(libs.flexmark.strikethrough)
    implementation(libs.flexmark.attributes)
    implementation(libs.jgit)
    implementation(libs.open.test.reporting.tooling)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)

    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    annotationProcessor(libs.picocli.codegen)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-Aproject=${project.group}/${project.name}")
}

// The tool works on the whole repository (templates in site/, sources of core-utils, git history),
// so its tests run from the repository root.
tasks.test {
    workingDir = rootDir
    useJUnitPlatform { excludeTags("integration-test", "demo") }
}

// Tests that work on the results of the core-utils build (its JavaDoc, test and coverage reports).
val integrationTest = tasks.register<Test>("integrationTest") {
    description = "Runs the tests tagged 'integration-test' against the reports of :core-utils"
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    workingDir = rootDir
    useJUnitPlatform { includeTags("integration-test") }
    dependsOn(":core-utils:javadoc", ":core-utils:test", ":core-utils:jacocoTestReport")
    shouldRunAfter(tasks.test)
}
tasks.check { dependsOn(integrationTest) }

// The demo tests (@Tag("demo")): templates, data, Java snippets and LaTeX next to the pictures they make, attached to
// the test report (TestReporter.publishFile). Their report is written next to its XML and the attached files, so the
// whole directory is the page: build/test-results/open-xml/demoTest -> GitHub Pages /main/th-tool/demo/.
val demoDir = layout.buildDirectory.dir("test-results/open-xml/demoTest")
val demoTest = tasks.register<Test>("demoTest") {
    description = "Runs the demo tests (tagged 'demo'): what th-tool and core-utils draw, with the sources"
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    workingDir = rootDir
    useJUnitPlatform { includeTags("demo") }
    shouldRunAfter(tasks.test)
}
tasks.check { dependsOn(demoTest) }

val openTestCliDemo: Configuration by configurations.creating
dependencies { openTestCliDemo(libs.open.test.reporting.cli) }
// the report is a page next to its pictures: the results are copied out of test-results (which the badges read)
val demoReportDir = layout.buildDirectory.dir("reports/demo")
val demoReportFiles = tasks.register<Sync>("demoReportFiles") {
    description = "Copies the results of the demo tests (XML and the attached pictures) into build/reports/demo"
    group = "verification"
    dependsOn(demoTest)
    from(layout.buildDirectory.dir("test-results/open-xml/demoTest"))
    into(layout.buildDirectory.dir("reports/demo"))
}
val demoHtml = tasks.register<JavaExec>("demoHtml") {
    description = "Turns the report of the demo tests into build/reports/demo/index.html, next to its pictures"
    group = "verification"
    dependsOn(demoReportFiles)
    // only local values in the argument provider: the configuration cache cannot keep references to this script
    val reportDir = layout.buildDirectory.dir("reports/demo")
    val xmlFiles = objects.fileTree().from(reportDir).matching { include("**/open-test-report*.xml") }
    outputs.file(reportDir.map { it.file("index.html") })
    classpath = openTestCliDemo
    mainClass = "org.opentest4j.reporting.cli.ReportingCli"
    argumentProviders.add(CommandLineArgumentProvider {
        listOf("html-report", "--output", reportDir.get().file("index.html").asFile.path) +
            xmlFiles.files.map { it.path }.sorted()
    })
}
tasks.named<Sync>("pages") {
    dependsOn(demoHtml)
    from(demoReportDir) { into("demo") }
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
