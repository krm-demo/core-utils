// Self-contained API documentation: JavaDoc with the {@cu.*} taglets of :core-utils-javadoc,
// plus the HTML test report and the coverage report next to it.
//
//   ./gradlew :<module>:docs   -> build/docs-site/ (javadoc + test-report/ + coverage/)
//
// The JavaDoc jar that is published contains the same site, so the documentation in any repository
// (and on javadoc.io) shows sources, test results, formulas and graphs.
//
// The GitHub links point at -Pcu.repo.ref=<tag> (set by the release workflow), else at the commit being built.

plugins {
    java
    jacoco
}

val taglets: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    taglets(project(":core-utils-javadoc"))
}

val repoRef = providers.gradleProperty("cu.repo.ref")
    .orElse(providers.environmentVariable("GITHUB_SHA"))
    .orElse("main")
val tagletsRoot = rootProject.layout.projectDirectory.dir("core-utils-javadoc/src/main/resources/org/krmdemo/javadoc")
val testResults = layout.buildDirectory.dir("test-results/test")
val repoRoot = rootProject.layout.projectDirectory.asFile.path

tasks.javadoc {
    dependsOn(tasks.test)
    inputs.files(taglets)
    inputs.dir(tagletsRoot)
    inputs.property("repoRef", repoRef)
    val tagletFiles: FileCollection = taglets
    val opts = options as StandardJavadocDocletOptions
    opts.taglets(
        "org.krmdemo.javadoc.SrcTaglet",
        "org.krmdemo.javadoc.TestedTaglet",
        "org.krmdemo.javadoc.ImgTaglet",
        "org.krmdemo.javadoc.LaTeXTaglet",
        "org.krmdemo.javadoc.LaTeXTaglet\$Block",
        "org.krmdemo.javadoc.DotTaglet",
    )
    opts.addStringOption("-add-script", tagletsRoot.file("cu-javadoc.js").asFile.path)
    opts.addStringOption("-add-stylesheet", tagletsRoot.file("cu-javadoc.css").asFile.path)
    // navigation on every page: the release catalog, the sources of exactly this version, its test and coverage reports
    val ref = repoRef.get()
    opts.addStringOption("top",
        "<nav class=\"cu-top\">" +
        "<a href=\"https://krm-demo.github.io/core-utils/\">core-utils &middot; release catalog</a>" +
        "<a href=\"https://github.com/krm-demo/core-utils/tree/$ref\">sources at ${ref.take(12)}</a>" +
        "<a href=\"{@docRoot}/test-report/index.html\">test report</a>" +
        "<a href=\"{@docRoot}/coverage/index.html\">coverage</a>" +
        "</nav>")
    opts.jFlags(
        "-Dcu.repo.url=https://github.com/krm-demo/core-utils",
        "-Dcu.repo.ref=${repoRef.get()}",
        "-Dcu.repo.root=$repoRoot",
        "-Dcu.img.root=$repoRoot",
        "-Dcu.test.results=${testResults.get().asFile.path}",
        "-Dcu.test.report=test-report",
    )
    doFirst {
        opts.tagletPath = tagletFiles.files.toList()
    }
}

// JavaDoc + test report + coverage report in one directory
val docs = tasks.register<Sync>("docs") {
    description = "Assembles JavaDoc with the test and coverage reports into build/docs-site"
    group = "documentation"
    from(tasks.javadoc)
    from(layout.buildDirectory.dir("reports/tests/test")) { into("test-report") }
    from(layout.buildDirectory.dir("reports/jacoco/test/html")) { into("coverage") }
    into(layout.buildDirectory.dir("docs-site"))
    dependsOn(tasks.test, tasks.jacocoTestReport)
}

tasks.withType<Jar>().matching { it.name == "javadocJar" }.configureEach {
    from(docs)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// the JavaDoc is part of the GitHub Pages of main too (see cu.java-conventions: "pages")
tasks.named<Sync>("pages") {
    from(tasks.javadoc) { into("apidocs") }
}
