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
    val version = project.version.toString()
    // the version this JavaDoc belongs to, the same page in the other versions (SiteLinks), and the gallery and the
    // demo tests of this very version (a release has its own since 21.64, #270)
    opts.addStringOption("top",
        AddKrmHead.header("core-utils", SiteLinks.ROOT, "${project.name} JavaDoc",
            "{@docRoot}/index.html",
            SiteLinks.nav(version, "${project.name}/index.html", "${project.name}/index.html") +
            "<a class=\"krm-aside\" href=\"https://github.com/krm-demo/core-utils/tree/$ref\">${project.version} &middot; " +
                "sources at ${ref.take(12)}</a>",
            SiteLinks.parent(version), SiteLinks.parentHref(version),
            // the row of every page (#270): the docs are <version>/<module>/, so the folder of the version is one up;
            // in main the tests of the row are main/<module>/tests/, the same report as test-report/ here
            SiteLinks.row(version, project.name, "javadoc", "{@docRoot}/../")))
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
    unpublished = "(^|/)test-results/"    // the attachments of the tests stay in the build (the CI artifact reports)
    project.version.toString().let { v ->
        parent = SiteLinks.parent(v)
        parentHref = SiteLinks.parentHref(v)
        versions = SiteLinks.nav(v, "${project.name}/test-report/index.html", "${project.name}/tests/index.html")
        row = SiteLinks.row(v, project.name, "tests", "{up}")
    }
    rowUp = "../../"                      // <version>/<module>/test-report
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
    into(layout.buildDirectory.dir("docs-site"))
}

tasks.withType<Jar>().matching { it.name == "javadocJar" }.configureEach {
    from(docs)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// the JavaDoc is part of the GitHub Pages of main too (see cu.java-conventions: "pages"), with the reports that its
// navigation bar and {@cu.tested} link to (test-report/, coverage/): main/<module>/ is laid out as /<version>/<module>/
// of a release, so the same page in another version is the same path (#270); apidocs/, its old address, redirects
tasks.named<Sync>("pages") {
    from(docs)
    from(rootProject.layout.projectDirectory.dir("site/redirects/apidocs")) { into("apidocs") }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE   // coverage/ is the same in the docs and in the reports of main
}
