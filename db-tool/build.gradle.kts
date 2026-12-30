plugins {
    id("cu.java-conventions")   // not cu.library-conventions: db-tool is not published while it is being built (#301)
    application
}

description = "Command-line tool that runs SQL on any JDBC database and shows the result in the console, as HTML and as SVG (#301)"

application {
    mainClass = "org.krmdemo.dbtool.DbTool"
}

tasks.jar {
    manifest {
        attributes("Main-Class" to application.mainClass.get())
    }
}

dependencies {
    implementation(project(":core-utils"))
    implementation(libs.picocli)
}
