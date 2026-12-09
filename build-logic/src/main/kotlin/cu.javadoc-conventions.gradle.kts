// Self-contained API documentation: JavaDoc with the {@cu.*} taglets of :core-utils-javadoc,
// plus the HTML test report and the coverage report next to it.
//
//   ./gradlew :<module>:docs   -> build/docs-site/ (javadoc + test-report/ + coverage/, and JaCoCo's jacoco/ for a
//                                 while: not in the JavaDoc jar)
//
// The JavaDoc jar that is published contains the same site, so the documentation in any repository
// (and on javadoc.io) shows sources, test results, formulas and graphs.
//
// The GitHub links point at -Pcu.repo.ref=<tag> (set by the release workflow), else at the commit being built.

plugins {
    java
    jacoco
}

val taglets = configurations.create("taglets") {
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
val krmKit = rootProject.layout.projectDirectory.dir("site/kit/v1")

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
    opts.addMultilineStringsOption("-add-stylesheet").value =
        listOf(tagletsRoot.file("cu-javadoc.css").asFile.path, krmKit.file("head.css").asFile.path)
    inputs.dir(krmKit)
    // the header of krm-demo.org with the version and the sources of exactly this version at its right end, then the
    // navigation: the release catalog, the test and coverage reports. No title on the overview: the header says it.
    title = null                          // Gradle would make it the -doctitle, an <h1> under the header
    opts.docTitle = null
    opts.windowTitle = "${project.name} ${project.version}"
    val ref = repoRef.get()
    opts.addStringOption("top",
        AddKrmHead.header("core-utils", "https://krm-demo.github.io/core-utils/", "${project.name} API",
            "{@docRoot}/index.html",
            "<a class=\"krm-aside\" href=\"https://github.com/krm-demo/core-utils/tree/$ref\">${project.version} &middot; " +
                "sources at ${ref.take(12)}</a>") +
        "<nav class=\"cu-top\">" +
        "<a href=\"https://krm-demo.github.io/core-utils/\">release catalog</a>" +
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
    // the fonts of the header next to head.css, which JavaDoc copies into resource-files/
    val fonts = krmKit.dir("fonts").asFile
    val out = destinationDir!!
    doLast {
        fonts.copyRecursively(out.resolve("resource-files/fonts"), overwrite = true)
    }
}

val headTestReport = tasks.register<AddKrmHead>("headTestReport") {
    description = "The test report (one page, cu-conventions) with the krm-demo.org header, in build/headed/test-report"
    group = "documentation"
    dependsOn(tasks.named("testReport"))
    from = layout.buildDirectory.dir("reports/cu-tests")
    kit = krmKit
    projectName = "core-utils"
    projectHome = "https://krm-demo.github.io/core-utils/"
    page = "${project.name} tests"
    repeatedHeadings = setOf("${project.name} tests")
    aside = project.version.toString().let { v ->
        providers.environmentVariable("GITHUB_SHA").map { "$v · ${it.take(8)}" }.orElse(v) }
    into = layout.buildDirectory.dir("headed/test-report")
}

// JavaDoc + test report + coverage report in one directory
val docs = tasks.register<Sync>("docs") {
    description = "Assembles JavaDoc with the test and coverage reports into build/docs-site"
    group = "documentation"
    from(tasks.javadoc)
    from(headTestReport) { into("test-report") }
    from(tasks.named("headCoverage")) { into("coverage") }
    // JaCoCo's own report next to ours, on the GitHub Pages of a release only (#111: compared for one release);
    // the JavaDoc jar, and so Maven Central, gets ours only
    from(tasks.named("headJacoco")) { into("jacoco") }
    into(layout.buildDirectory.dir("docs-site"))
}

tasks.withType<Jar>().matching { it.name == "javadocJar" }.configureEach {
    from(docs) { exclude("jacoco/**") }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// the JavaDoc is part of the GitHub Pages of main too (see cu.java-conventions: "pages"), with the reports that its
// navigation bar and {@cu.tested} link to (test-report/, coverage/), as in the docs of a release
tasks.named<Sync>("pages") {
    from(docs) { into("apidocs"); exclude("jacoco/**") }
}
