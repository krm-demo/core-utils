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
    useJUnitPlatform { excludeTags("integration-test") }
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

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}
