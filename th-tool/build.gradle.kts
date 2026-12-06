plugins {
    id("cu.library-conventions")
    id("cu.javadoc-conventions")
    application
    alias(libs.plugins.graalvm.native)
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

    // ThToolFeature: used only when native-image builds the native binary (provided by GraalVM there)
    compileOnly(libs.graalvm.nativeimage)
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    annotationProcessor(libs.picocli.codegen)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)
}

// the option of picocli's annotation processor, which runs only on the main sources (not on the tests)
tasks.compileJava {
    options.compilerArgs.add("-Aproject=${project.group}/${project.name}")
}

// th-tool as a native binary of GraalVM: ./gradlew :th-tool:nativeCompile -> th-tool/build/native/nativeCompile/th-tool
// It needs GraalVM 25 in GRAALVM_HOME (or JAVA_HOME). What it may reach by reflection is described in
// src/main/resources/META-INF/native-image (see native-image/README.md); the examples check the binary with
//   ./gradlew :th-tool:cliExamplesTest -Pth-tool.cmd=$PWD/th-tool/build/native/nativeCompile/th-tool
graalvmNative {
    toolchainDetection = false
    binaries.named("main") {
        imageName = "th-tool"
        sharedLibrary = false
        mainClass = application.mainClass
        // the binary runs on every CPU of its architecture, not only on CPUs like the one of the build
        buildArgs.add("-march=compatibility")
    }
}

// The tool works on the whole repository (templates in site/, sources of core-utils, git history),
// so its tests run from the repository root.
tasks.test {
    workingDir = rootDir
    useJUnitPlatform { excludeTags("integration-test", "demo", "cli-examples") }
}

// Every example of the help (ThToolExamples), run as written in bash and zsh against the installed launcher.
// -Pth-tool.cmd="jbang io.github.krm-demo:th-tool:<version>" runs them against a released version instead.
val cliExamplesTest = tasks.register<Test>("cliExamplesTest") {
    description = "Runs every example of the help of th-tool in a real shell, each in an empty directory"
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("cli-examples") }
    dependsOn(tasks.named("installDist"))
    val bin = layout.buildDirectory.dir("install/th-tool/bin").get().asFile.path
    val cmd = providers.gradleProperty("th-tool.cmd").orElse("")
    val cuVersion = providers.gradleProperty("cu.jbang.version").orElse("")
    inputs.property("th-tool.cmd", cmd)
    systemProperty("th-tool.bin", bin)
    systemProperty("th-tool.env.report", layout.buildDirectory.dir("reports/th-tool-environment").get().asFile.path)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Dth-tool.cmd=" + cmd.get(), "-Dcu.jbang.version=" + cuVersion.get())
    })
    outputs.upToDateWhen { false }  // it runs the launcher, whose inputs Gradle does not see
    shouldRunAfter(tasks.test)
}
tasks.check { dependsOn(cliExamplesTest) }

// The README of th-tool and docs/jbang-installation.md repeat the help and the examples word for word (ThToolDocsTest)
tasks.register<JavaExec>("updateDocs") {
    description = "Writes the help and the examples of th-tool into th-tool/README.md and docs/jbang-installation.md"
    group = "documentation"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "org.krmdemo.thtool.ThToolDocs"
    workingDir = rootDir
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

val openTestCliDemo = configurations.create("openTestCliDemo")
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
