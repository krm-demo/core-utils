plugins {
    id("cu.java-conventions")   // not cu.library-conventions: db-tool is not published while it is being built (#301)
    application
}

description = "Command-line tool that runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG (#301)"

application {
    mainClass = "org.krmdemo.dbtool.DbTool"
    // drivers with native code (SQLite, DuckDB) load it without a warning
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get())
    }
}

dependencies {
    implementation(project(":core-utils"))
    implementation(libs.picocli)
    runtimeOnly(libs.h2)          // jdbc:h2:mem: works without a server; the tests use it too
    runtimeOnly(libs.postgresql)  // the one database server it comes with; others: --driver-jar (#307)
    testRuntimeOnly(libs.postgresql)
    testImplementation(libs.h2)
}
