plugins {
    id("cu.library-conventions")
    id("cu.javadoc-conventions")
    application
}

description = "Command-line tool that runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG (#301)"

application {
    mainClass = "org.krmdemo.dbtool.DbTool"
    // drivers with native code (SQLite, DuckDB) load it without a warning
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

// the option of picocli's annotation processor, which runs only on the main sources (not on the tests)
tasks.compileJava {
    options.compilerArgs.add("-Aproject=${project.group}/${project.name}")
}

tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get())
    }
}

dependencies {
    implementation(project(":core-utils"))
    implementation(libs.picocli)
    annotationProcessor(libs.picocli.codegen)   // checks the commands, writes their native-image configuration (pg-tool, #322)
    runtimeOnly(libs.h2)          // jdbc:h2:mem: works without a server; the tests use it too
    runtimeOnly(libs.postgresql)  // the one database server it comes with; others: --driver-jar (#307)
    testRuntimeOnly(libs.postgresql)
    testImplementation(libs.h2)
}

// the demo page (db-tool/examples/pg-stat-statements, the recording of #308) with the krm-demo.org header, in
// build/headed/demo; the pages of the module carry it: main/db-tool/demo/index.html (#321)
val headDemo = tasks.register<AddKrmHead>("headDemo") {
    description = "The demo page of db-tool with the krm-demo.org header, in build/headed/demo"
    group = "documentation"
    from = layout.projectDirectory.dir("examples/pg-stat-statements")
    kit = rootProject.layout.projectDirectory.dir("site/kit/v1")
    projectName = "core-utils"
    projectHome = "https://krm-demo.github.io/core-utils/"
    page = "db-tool demo"
    parent = SiteLinks.parent(project.version.toString())
    parentHref = if (SiteLinks.isRelease(project.version.toString())) SiteLinks.parentHref(project.version.toString())
        else "../../index.html"
    versions = SiteLinks.nav(project.version.toString(), null, "db-tool/demo/index.html")
    row = SiteLinks.row(project.version.toString(), "db-tool", null, "{up}")
    rowUp = "../../"
    metaDescription = "db-tool, a command-line tool that runs SQL on any JDBC database: a recorded session with a PostgreSQL, " +
        "the result as a sortable HTML page, an animated SVG and a GIF."
    into = layout.buildDirectory.dir("headed/demo")
}
tasks.named<Sync>("pages") {
    from(headDemo) { into("demo") }
}
