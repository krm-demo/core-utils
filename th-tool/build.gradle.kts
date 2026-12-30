import java.util.zip.ZipFile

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
    implementation(project(":cu-reports"))
    // the index of utility classes behind the template variable "cu" (and @CU for the test utilities)
    implementation(project(":core-utils-index"))
    testAnnotationProcessor(project(":core-utils-index"))
    implementation(platform(libs.jackson.bom))
    implementation(libs.jackson.databind)
    implementation(libs.jackson.xml)
    implementation(libs.jackson.yaml)   // --var-file person=person.yaml, files.yaml(...)
    implementation(libs.commons.lang3)
    implementation(libs.commons.text)
    implementation(libs.commons.io)     // Uncheck, IOSupplier (core-utils keeps commons-io to itself)
    implementation(libs.picocli)
    implementation(libs.thymeleaf)
    implementation(libs.flexmark)
    implementation(libs.flexmark.tables)
    implementation(libs.flexmark.strikethrough)
    implementation(libs.flexmark.attributes)
    implementation(libs.jgit)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)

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

// The tool works on the whole repository (templates in site/, sources of core-utils, git history),
// so its tests run from the repository root.
tasks.test {
    workingDir = rootDir
    // site/th-test-site reads the JaCoCo report of core-utils (a badge): when both run, it must be written first, or
    // the demo is rendered from a half-written report (ProcessDirGoldenTest saw that on macOS)
    mustRunAfter(":core-utils:jacocoTestReport")
    // the examples that the tests render and compare (the recordings, the gallery ...): a changed file there runs them
    // again instead of an up-to-date or cached result
    inputs.dir(rootProject.layout.projectDirectory.dir("examples/th-tool"))
        .withPropertyName("examples").withPathSensitivity(PathSensitivity.RELATIVE)
    // -Pth-tool.skipTags=race leaves out more tags, like the slow race test of ProcessDirGoldenTest
    val skipTags = providers.gradleProperty("th-tool.skipTags").orNull?.split(",")?.map { it.trim() } ?: emptyList()
    useJUnitPlatform { excludeTags("integration-test", "demo", "cli-examples", *skipTags.toTypedArray()) }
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
    systemProperty("cu.root", rootDir.path)   // RecipesIT reads examples/th-tool/recipes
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
    // without the tests of core-utils (-x test: publishToMavenLocal -x test of os-test.yml) there is no JaCoCo report
    // for site/th-test-site to read; the build cache hid it until a change of the sources of core-utils (#226)
    val jacocoXml = rootProject.layout.projectDirectory.file("core-utils/build/reports/jacoco/test/jacocoTestReport.xml")
    onlyIf("there is a JaCoCo report of core-utils") { jacocoXml.asFile.isFile }
}
tasks.check { dependsOn(integrationTest) }

// The demo tests (@Tag("demo")): templates, data, Java snippets and LaTeX next to the pictures they make, attached to
// the test report (TestReporter.publishFile). They are on the one test page of th-tool with every other run (#288):
// main/th-tool/tests/index.html#demo shows them with their pictures (testReportRuns copies the files next to it).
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

// The old address of the page of the demo tests (main/th-tool/demo/, /<version>/th-tool/demo/) leads to the test page
// with the demo tests shown; a link to a single test (#c-<class>) arrives there too (a script keeps the fragment, the
// refresh is the way without one).
fun demoRedirect(name: String, tests: String) = tasks.register(name) {
    description = "The old page of the demo tests: a redirect to $tests#demo, in build/$name"
    group = "documentation"
    val page = layout.buildDirectory.file("$name/index.html")
    outputs.file(page)
    doLast {
        page.get().asFile.apply { parentFile.mkdirs() }.writeText("""
            <!DOCTYPE html>
            <!-- the demo tests are on the test page now (#288): this old address leads there, with the demo tests shown -->
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Demo tests · th-tool</title>
              <meta name="robots" content="noindex">
              <meta http-equiv="refresh" content="0; url=$tests#demo">
              <script>location.replace("$tests" + (location.hash || "#demo"));</script>
            </head>
            <body>
            <p>The demo tests are on the test page now: <a href="$tests#demo">the demo tests of th-tool</a>.</p>
            </body>
            </html>
            """.trimIndent() + "\n")
    }
}
val demoRedirectMain = demoRedirect("demoRedirectMain", "../tests/index.html")
val demoRedirectRelease = demoRedirect("demoRedirectRelease", "../test-report/index.html")

// the gallery (examples/th-tool/gallery/rendered, checked by GalleryExampleTest) as GitHub Pages shows it: the example
// itself stays without the header, a copy gets it (main-pages.yml puts build/headed/gallery on /main/gallery/)
val headGallery = tasks.register<AddKrmHead>("headGallery") {
    description = "The rendered gallery with the krm-demo.org header, in build/headed/gallery"
    group = "documentation"
    from = rootProject.layout.projectDirectory.dir("examples/th-tool/gallery/rendered")
    kit = rootProject.layout.projectDirectory.dir("site/kit/v1")
    projectName = "core-utils"
    projectHome = "https://krm-demo.github.io/core-utils/"
    page = "gallery"
    parent = SiteLinks.parent(project.version.toString())
    parentHref = if (SiteLinks.isRelease(project.version.toString())) SiteLinks.parentHref(project.version.toString())
        else "../index.html"
    versions = SiteLinks.nav(project.version.toString(), "gallery/index.html", "gallery/index.html")
    row = SiteLinks.row(project.version.toString(), null, "gallery", "{up}")
    rowUp = "../"
    metaDescription = "Plots, formulas and SVG that adapts, made by th-tool and core-utils (Java): plots of functions, LaTeX " +
        "formulas as paths, a plot in five steps up to a responsive picture with a coordinate cross, SVG and the viewport, recordings."
    dropFirstHeading = true   // "th-tool gallery: ..." would repeat the header
    into = layout.buildDirectory.dir("headed/gallery")
}
// the viewport demo (examples/th-tool/viewport/rendered, checked by ViewportExampleTest): main-pages.yml puts
// build/headed/viewport on /main/viewport/
val headViewport = tasks.register<AddKrmHead>("headViewport") {
    description = "The viewport demo (SVG and the viewport) with the krm-demo.org header, in build/headed/viewport"
    group = "documentation"
    from = rootProject.layout.projectDirectory.dir("examples/th-tool/viewport/rendered")
    kit = rootProject.layout.projectDirectory.dir("site/kit/v1")
    projectName = "core-utils"
    projectHome = "https://krm-demo.github.io/core-utils/"
    page = "svg viewport"
    parent = SiteLinks.parent(project.version.toString())
    parentHref = if (SiteLinks.isRelease(project.version.toString())) SiteLinks.parentHref(project.version.toString())
        else "../index.html"
    versions = SiteLinks.nav(project.version.toString(), "viewport/index.html", "viewport/index.html")
    row = SiteLinks.row(project.version.toString(), null, null, "{up}")
    rowUp = "../"
    metaDescription = "SVG and the viewport, live: resize a picture and see which of its @media and @container rules match, and " +
        "why; an <img> measures its box, an inline <svg> the window."
    into = layout.buildDirectory.dir("headed/viewport")
}
val headRecord = tasks.register<AddKrmHead>("headRecord") {
    description = "The recordings of th-tool record (examples/th-tool/record) with the krm-demo.org header, in build/headed/record"
    group = "documentation"
    from = rootProject.layout.projectDirectory.dir("examples/th-tool/record")
    kit = rootProject.layout.projectDirectory.dir("site/kit/v1")
    projectName = "core-utils"
    projectHome = "https://krm-demo.github.io/core-utils/"
    page = "recordings"
    pageHref = "../gallery/index.html#recordings"   // the folder has no index: its section of the gallery shows them all
    parent = SiteLinks.parent(project.version.toString())
    parentHref = if (SiteLinks.isRelease(project.version.toString())) SiteLinks.parentHref(project.version.toString())
        else "../index.html"
    versions = SiteLinks.nav(project.version.toString(), "gallery/index.html#recordings", "gallery/index.html#recordings")
    row = SiteLinks.row(project.version.toString(), null, null, "{up}")
    rowUp = "../"
    metaDescription = "th-tool record: a terminal pipe recorded and drawn as the terminal showed it, as SVG, an animated SVG, PNG, " +
        "GIF and an HTML player."
    into = layout.buildDirectory.dir("headed/record")
}
tasks.named<Sync>("pages") {
    from(demoRedirectMain) { into("demo") }
    dependsOn(headGallery, headRecord, headViewport)
}
// what a release publishes besides the docs of its modules (#270): its own gallery (with the recordings and the
// viewport demo it links to) and the old address of its demo tests, laid out as on GitHub Pages: /<version>/gallery/,
// /<version>/record/, /<version>/viewport/, /<version>/th-tool/demo/ (a redirect to its test report since #288;
// release-internal.yml uploads it, pages.yml puts it there)
tasks.register<Sync>("releasePages") {
    description = "The gallery, the recordings, the viewport demo and the old address of the demo tests (a redirect) of a release, in build/release-pages"
    group = "documentation"
    from(headGallery) { into("gallery") }
    from(headRecord) { into("record") }
    from(headViewport) { into("viewport") }
    from(demoRedirectRelease) { into("th-tool/demo") }
    into(layout.buildDirectory.dir("release-pages"))
}

tasks.named<JavaExec>("run") {
    workingDir = rootDir
}

// th-tool runs on Java 21, the minimal release of core-utils: no library on its runtime classpath may need a newer
// JVM. JGit 8 (class file version 69, Java 25) came in with a Dependabot update, whose build on JDK 25 passed, and
// th-tool 21.53 to 21.56.1 failed on Java 21 with UnsupportedClassVersionError (#217). Part of "check".
val checkRuntimeJava by tasks.registering {
    description = "Fails when a library on the runtime classpath of th-tool needs a newer Java than 21"
    val jars = configurations.runtimeClasspath.get().incoming.artifacts.artifactFiles
    inputs.files(jars)
    doLast {
        val tooNew = jars.files.filter { it.name.endsWith(".jar") }.mapNotNull { jar ->
            ZipFile(jar).use { zip ->
                val newest = zip.entries().asSequence()
                    .filter { it.name.endsWith(".class") && !it.name.startsWith("META-INF/") }
                    .maxOfOrNull { entry ->
                        zip.getInputStream(entry).use { input ->
                            val head = input.readNBytes(8)
                            if (head.size < 8) 0 else ((head[6].toInt() and 0xff) shl 8) or (head[7].toInt() and 0xff)
                        }
                    } ?: 0
                if (newest > 65) "${jar.name}: class file version $newest (Java ${newest - 44})" else null
            }
        }
        check(tooNew.isEmpty()) {
            "th-tool must run on Java 21, but these libraries need a newer Java:\n  " + tooNew.joinToString("\n  ")
        }
    }
}
tasks.named("check") { dependsOn(checkRuntimeJava) }

// The official MCP Java client, only to test the server of `th-tool mcp` (ThToolMcpClientTest, src/test-mcp/java);
// never in the tool itself. A rare artifact that a corporate Artifactory mirror may lack in this version (#276), so
// only in CI by default, like the plugin modules: -Pcu.mcp=true adds it locally, -Pcu.mcp=false leaves it out.
// ThToolMcpTest (the protocol line by line) runs in every build.
if (providers.gradleProperty("cu.mcp").getOrElse((providers.environmentVariable("CI").getOrElse("") == "true").toString()) != "false") {
    sourceSets.test { java.srcDir("src/test-mcp/java") }
    dependencies {
        testImplementation(libs.mcp.core)
        testImplementation(libs.mcp.jackson3)
    }
}

