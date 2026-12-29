plugins {
    id("cu.library-conventions")
    id("cu.javadoc-conventions")
}

description = "Java utilities: collectors and streams, files and resources, JSON with Jackson, Mono and Flux helpers, dumps of any object as JSON or YAML in text, ANSI, HTML or SVG, build and system info"

dependencies {
    api(platform(libs.jackson.bom))
    api(libs.jackson.databind)
    // java.time support registered inside CuJson; none of its types are in our API
    implementation(libs.jackson.jsr310)
    // Mono and Flux of CuMono and CuFlux are in the public API, so reactor-core stays api (POM scope "compile")
    api(libs.reactor.core)
    // Apache Commons: used inside, never in a public or protected signature, so implementation (POM scope "runtime"):
    // users still get them at run time, but code that calls them must declare them itself (since 21.50)
    implementation(libs.commons.lang3)
    implementation(libs.commons.text)
    implementation(libs.commons.io)
    // JsonPath for the filters and highlights of CuDump (on Jackson trees)
    implementation(libs.json.path)

    // @CU marks the utility classes for the th-tool variable "cu"; only the generated index
    // META-INF/cu/utilities ends up in the jar, so this is not a dependency of core-utils users
    compileOnly(project(":core-utils-index"))
    annotationProcessor(project(":core-utils-index"))

    // the round trip of a Lombok builder (@Jacksonized) in the tests of JsonReadOnly
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    testImplementation(libs.reactor.test)
    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.logback.classic)
}

tasks.javadoc {
    (options as StandardJavadocDocletOptions).apply {
        overview = file("src/main/javadoc/overview.html").path
        windowTitle = "core-utils ${project.version}"
        addBooleanOption("linksource", true)
        // {@snippet file=...} examples are taken from the sources and the tests
        addStringOption("-snippet-path", listOf("src/main/java", "src/test/java")
            .joinToString(File.pathSeparator) { file(it).path })
    }
}

// The examples of the Agent Skill skills/core-utils are tests (org.krmdemo.examples); this writes them into its pages
// with their imports and what they print (SkillDocsTest fails when a page is behind)
tasks.register<JavaExec>("updateDocs") {
    description = "Writes the examples of the Agent Skill skills/core-utils into its pages"
    group = "documentation"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "org.krmdemo.examples.SkillDocs"
    workingDir = rootDir
}
