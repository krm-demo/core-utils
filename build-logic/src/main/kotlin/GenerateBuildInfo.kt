import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Writes `META-INF/maven/<group>/<artifact>/maven-project.properties` with the coordinates and the version of the
 * module, which `org.krmdemo.techlabs.core.buildinfo.MavenBuildInfo` reads at runtime.
 */
abstract class GenerateBuildInfo : DefaultTask() {

    @get:Input
    abstract val projectGroup: Property<String>

    @get:Input
    abstract val projectArtifact: Property<String>

    @get:Input
    abstract val projectVersion: Property<String>

    @get:Input
    abstract val minimalJavaVersion: Property<String>

    /** Build time, truncated to minutes, so that repeated builds within a minute stay up to date. */
    @get:Input
    abstract val buildDateTime: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    init {
        buildDateTime.convention(Instant.now().truncatedTo(ChronoUnit.MINUTES).toString())
    }

    @TaskAction
    fun generate() {
        val version = projectVersion.get()
        val match = Regex("""^(\d+)\.(\d+)(?:\.(\d+))?(?:-(.+))?$""").find(version)
        val props = sortedMapOf(
            "maven-project.group" to projectGroup.get(),
            "maven-project.artifact" to projectArtifact.get(),
            "maven-project.version" to version,
            "maven-project.build-date-time" to buildDateTime.get(),
            "minimal.java.version" to minimalJavaVersion.get(),
            "parsedVersion.majorVersion" to (match?.groupValues?.get(1) ?: "0"),
            "parsedVersion.minorVersion" to (match?.groupValues?.get(2) ?: "0"),
            "parsedVersion.incrementalVersion" to (match?.groupValues?.get(3)?.ifEmpty { "0" } ?: "0"),
            "parsedVersion.qualifier" to (match?.groupValues?.get(4) ?: ""),
        )
        val dir = outputDir.get().asFile
            .resolve("META-INF/maven/${projectGroup.get()}/${projectArtifact.get()}")
        dir.mkdirs()
        dir.resolve("maven-project.properties").writeText(
            props.entries.joinToString(separator = "\n", postfix = "\n") { (k, v) ->
                "$k=" + v.replace("\\", "\\\\").replace(":", "\\:")
            }
        )
    }
}
