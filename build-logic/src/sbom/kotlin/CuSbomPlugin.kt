import org.cyclonedx.gradle.CyclonedxDirectTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

/**
 * The plugin `cu.sbom-conventions`: the CycloneDX SBOM of a library, what its users get at run time (runtimeClasspath
 * = the POM's compile and runtime scopes), with versions, licenses and hashes. Published as
 * `<artifact>-<version>-cyclonedx.json` and `.xml`, signed like the jar, so a scanner of a repository that mirrors
 * Maven Central can read it.
 *
 * Applied by cu.library-conventions, and only compiled into build-logic in CI or with `-Pcu.sbom=true`: the plugin
 * org.cyclonedx.bom is on the Gradle Plugin Portal only, which a corporate mirror may lack (build-logic/build.gradle.kts).
 * A plain class, not a precompiled script: those are found only in src/main/kotlin, so they can't be left out.
 */
class CuSbomPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply("maven-publish")
        project.pluginManager.apply("org.cyclonedx.bom")

        val sbom = project.tasks.named("cyclonedxDirectBom", CyclonedxDirectTask::class.java) {
            includeConfigs.set(listOf("runtimeClasspath"))
            failOnUnresolvedDependencies.set(true)
        }
        // the plugin also registers the aggregate task "cyclonedxBom" on every project it is applied to: not needed here
        project.tasks.named("cyclonedxBom") { enabled = false }

        // the SBOM goes into the library's own publication, never into the marker publications of a Gradle plugin
        project.extensions.getByType(PublishingExtension::class.java).publications
            .matching { it.name == "maven" || it.name == "pluginMaven" }
            .withType(MavenPublication::class.java).configureEach {
                artifact(sbom.flatMap { it.jsonOutput }) { classifier = "cyclonedx"; extension = "json"; builtBy(sbom) }
                artifact(sbom.flatMap { it.xmlOutput }) { classifier = "cyclonedx"; extension = "xml"; builtBy(sbom) }
            }
    }
}
