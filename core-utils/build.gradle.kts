plugins {
    id("cu.library-conventions")
    id("cu.javadoc-conventions")
}

description = "Java utilities: collectors and streams, files and resources, JSON with Jackson, Mono and Flux helpers, dumps of any object as JSON or YAML in text, ANSI, HTML or SVG, build and system info"

dependencies {
    api(platform(libs.jackson.bom))
    api(libs.jackson.databind)
    api(libs.jackson.jsr310)
    // api: one dependency on core-utils gives its users Jackson and Apache Commons too, on the versions tested here
    api(libs.commons.lang3)
    api(libs.commons.text)
    api(libs.commons.io)
    // Mono and Flux of CuMono and CuFlux; api, so a JBang script needs only one //DEPS line
    api(libs.reactor.core)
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
        docTitle = "core-utils ${project.version}"
        addBooleanOption("linksource", true)
        // {@snippet file=...} examples are taken from the sources and the tests
        addStringOption("-snippet-path", listOf("src/main/java", "src/test/java")
            .joinToString(File.pathSeparator) { file(it).path })
    }
}
