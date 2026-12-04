// The Gradle plugin of th-tool (id "io.github.krm-demo.th-tool"): renders the example pages of th-tool
// (jacoco-coverage, build-info, runtime-info) and processes directories of templates in a build.
// It runs th-tool in a separate JVM, so the build classpath gets nothing but this small plugin.
//
// Published to Maven Central with the other artifacts, together with its plugin marker
// (io.github.krm-demo.th-tool:io.github.krm-demo.th-tool.gradle.plugin), so that
//     plugins { id("io.github.krm-demo.th-tool") version "<version>" }
// finds it with mavenCentral() in pluginManagement.repositories.

plugins {
    id("cu.library-conventions")
    `java-gradle-plugin`
}

description = "Gradle plugin of th-tool: single-page JaCoCo coverage, build-info and runtime-info pages, templates processed in a build"

gradlePlugin {
    isAutomatedPublishing = false   // the publications are below: the jar of cu.library-conventions and the marker
    plugins {
        create("thTool") {
            id = "io.github.krm-demo.th-tool"
            implementationClass = "org.krmdemo.thtool.gradle.ThToolPlugin"
            displayName = "th-tool"
            description = project.description
        }
    }
}

// The plugin marker: a POM that points from the plugin id to the jar of the plugin
publishing.publications.create<MavenPublication>("pluginMarker") {
    groupId = "io.github.krm-demo.th-tool"
    artifactId = "io.github.krm-demo.th-tool.gradle.plugin"
    pom {
        packaging = "pom"
        val (group, artifact, version) = Triple(project.group.toString(), project.name, project.version.toString())
        withXml {
            asNode().appendNode("dependencies").appendNode("dependency").apply {
                appendNode("groupId", group)
                appendNode("artifactId", artifact)
                appendNode("version", version)
            }
        }
    }
}

// th-tool itself (its jar and runtime classpath) for the tests that run it
val thToolUnderTest: Configuration by configurations.creating {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
        attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
    }
}

dependencies {
    thToolUnderTest(project(":th-tool"))
    testImplementation(gradleTestKit())
}

tasks.withType<Test>().configureEach {
    val thToolClasspath: FileCollection = thToolUnderTest
    inputs.files(thToolClasspath).withPropertyName("thToolClasspath").withNormalizer(ClasspathNormalizer::class)
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        listOf("-Dth-tool.classpath=" + thToolClasspath.asPath)
    })
    systemProperty("jacoco-sample", rootDir.resolve("th-tool/src/test/resources/jacoco-sample/jacoco.xml").path)
}
