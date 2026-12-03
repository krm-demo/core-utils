plugins {
    id("cu.library-conventions")
}

description = "Utilities for core Java: collections and streams, files and resources, JSON/YAML dumps in color, build info"

dependencies {
    api(platform(libs.jackson.bom))
    api(libs.jackson.databind)
    api(libs.jackson.jsr310)
    api(libs.commons.lang3)
    implementation(libs.commons.text)
    implementation(libs.commons.io)
    implementation(libs.picocli)

    testImplementation(libs.slf4j.api)
    testRuntimeOnly(libs.logback.classic)
}

tasks.javadoc {
    (options as StandardJavadocDocletOptions).apply {
        overview = file("src/main/javadoc/overview.html").path
        windowTitle = "core-utils ${project.version}"
        docTitle = "core-utils ${project.version}"
        addStringOption("-add-stylesheet", file("src/main/javadoc/javadoc-core-utils.css").path)
        addBooleanOption("linksource", true)
        // {@snippet file=...} examples are taken from the sources and the tests
        addStringOption("-snippet-path", listOf("src/main/java", "src/test/java")
            .joinToString(File.pathSeparator) { file(it).path })
    }
}
