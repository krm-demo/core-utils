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
