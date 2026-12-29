plugins {
    id("cu.library-conventions")
}

description = "Test and coverage reports from build results, as HTML pages without JavaScript (JUnit, Open Test Reporting, JaCoCo); badges of the version, Maven Central, the tests and the coverage as shields.io links, Markdown, HTML or locally drawn SVG. JDK only. Formerly core-utils-badges"

// no dependencies: JDK only

// The old name: core-utils-badges until 21.57. From 21.58 on, every version of it is a jar without classes whose POM
// depends on cu-reports of the same version: a build that still asks for io.github.krm-demo:core-utils-badges gets
// cu-reports, with the same classes (the package stays org.krmdemo.badges). Not a Maven <relocation>: Maven and Gradle
// would follow one, but exec-maven-plugin's <executableDependency> on core-utils-badges (ai-plans-instr) finds nothing
// then ("No dependency of the plugin matches"). publishToMavenLocal publishes it too, so a laptop with a checkout of
// core-utils and an older build that names the old artifact keeps working.
val oldNameJar = tasks.register<Jar>("oldNameJar") {
    description = "The jar of the old name core-utils-badges: no classes, only LICENSE and NOTICE"
    archiveBaseName = "core-utils-badges"
}
val oldNameSourcesJar = tasks.register<Jar>("oldNameSourcesJar") {
    archiveBaseName = "core-utils-badges"
    archiveClassifier = "sources"
}
val oldNameJavadocJar = tasks.register<Jar>("oldNameJavadocJar") {
    archiveBaseName = "core-utils-badges"
    archiveClassifier = "javadoc"
}
publishing.publications.create<MavenPublication>("oldName") {
    // local strings in withXml: the configuration cache keeps no script object (a top-level val would be one)
    val cuGroup = project.group.toString()
    val cuVersion = project.version.toString()
    artifactId = "core-utils-badges"
    artifact(oldNameJar)
    artifact(oldNameSourcesJar)
    artifact(oldNameJavadocJar)
    pom {
        name = "core-utils-badges"
        description = "Renamed to io.github.krm-demo:cu-reports: this artifact has no classes and only depends on it"
        withXml {
            asNode().appendNode("dependencies").appendNode("dependency").apply {
                appendNode("groupId", cuGroup)
                appendNode("artifactId", "cu-reports")
                appendNode("version", cuVersion)
                appendNode("scope", "compile")
            }
        }
    }
}

// the layout tests read the header kit of the site (CoverageReportPageTest, KrmHeadLinksTest): a change of it runs them again
tasks.test {
    inputs.file(rootProject.layout.projectDirectory.file("site/kit/v1/head.css"))
        .withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("krmKit")
}
