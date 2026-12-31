// pg-tool (#322): db-tool with the PostgreSQL driver alone, the same commands and options. A native binary (GraalVM)
// cannot load drivers at run time, so the native build serves PostgreSQL and the databases that speak its protocol;
// db-tool on the JVM stays the tool for any JDBC database. Not published yet: the native binaries and their channels
// come first (#323), and publishing needs the owner's yes.

plugins {
    id("cu.java-conventions")
    application
}

description = "Command-line tool that runs SQL on PostgreSQL and the databases that speak its protocol, and shows the result in the console, as HTML and as SVG (#322)"

application {
    mainClass = "org.krmdemo.pgtool.PgTool"
}

tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get())
    }
}

dependencies {
    implementation(project(":db-tool")) {
        exclude(group = "com.h2database")   // PostgreSQL alone
    }
    implementation(libs.picocli)                // the commands are those of db-tool, with their native-image configuration
    runtimeOnly(libs.postgresql)                // its native-image metadata: the GraalVM Reachability Metadata repository
}

