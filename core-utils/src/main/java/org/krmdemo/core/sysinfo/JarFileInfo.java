package org.krmdemo.core.sysinfo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import org.krmdemo.core.io.MoreProperties;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Properties;
import java.util.TreeMap;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.krmdemo.core.collect.MoreStreams.sortedMap;

/**
 * What a jar file tells about itself, read at once by {@link #read(Path)} (the jar is closed afterwards):
 * its manifest and the Maven projects packed in it.
 * <p>
 * A Maven project is described in a jar by {@code META-INF/maven/<group>/<artifact>/pom.properties}
 * (written by Maven) and by {@code maven-project.properties} next to it (written by the builds of
 * {@code core-utils}, see {@link org.krmdemo.core.buildinfo.MavenBuildInfo}); both are merged under
 * the key {@code <group>:<artifact>}. Like every map of {@code core-utils}, blank values are left out.
 * <p>
 * {@code th-tool example build-info} renders it as a web page.
 *
 * @param path             the jar file
 * @param sizeBytes        its size in bytes
 * @param lastModified     when it was last modified
 * @param entriesCount     the number of entries (files and directories) in it
 * @param manifestMain     the main attributes of its manifest (empty without a manifest)
 * @param manifestSections the per-entry sections of its manifest, by the name of the entry
 * @param mavenProjects    the Maven projects in it, by {@code <group>:<artifact>}
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@JsonPropertyOrder(alphabetic = true)
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record JarFileInfo(
    Path path,
    long sizeBytes,
    Instant lastModified,
    int entriesCount,
    NavigableMap<String, String> manifestMain,
    NavigableMap<String, NavigableMap<String, String>> manifestSections,
    NavigableMap<String, NavigableMap<String, String>> mavenProjects
) {

    private static final Pattern MAVEN_PROPS = Pattern.compile(
        "^META-INF/maven/(?<group>[^/]+)/(?<artifact>[^/]+)/(?:pom|maven-project)\\.properties$");

    /**
     * @param jarPath the path of a jar file
     * @return what the jar tells about itself
     * @throws UncheckedIOException if the file cannot be read as a jar
     */
    public static JarFileInfo read(Path jarPath) {
        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            return read(jarFile, jarPath);
        } catch (IOException ioEx) {
            throw new UncheckedIOException("could not read the jar file '" + jarPath + "'", ioEx);
        }
    }

    static JarFileInfo read(JarFile jarFile, Path jarPath) throws IOException {
        Manifest manifest = jarFile.getManifest();
        NavigableMap<String, NavigableMap<String, String>> mavenProjects = new TreeMap<>();
        for (JarEntry entry : Collections.list(jarFile.entries())) {
            Matcher matcher = MAVEN_PROPS.matcher(entry.getName());
            if (matcher.matches()) {
                mavenProjects.computeIfAbsent(matcher.group("group") + ":" + matcher.group("artifact"), k -> new TreeMap<>())
                    .putAll(props(jarFile, entry));
            }
        }
        return new JarFileInfo(
            jarPath.toAbsolutePath().normalize(),
            Files.size(jarPath),
            Files.getLastModifiedTime(jarPath).toInstant(),
            jarFile.size(),
            manifest == null ? new TreeMap<>() : attrs(manifest.getMainAttributes()),
            manifest == null ? new TreeMap<>() : sections(manifest.getEntries()),
            mavenProjects
        );
    }

    private static NavigableMap<String, String> props(JarFile jarFile, JarEntry entry) throws IOException {
        try (InputStream in = jarFile.getInputStream(entry)) {
            Properties props = new Properties();
            props.load(in);
            return sortedMap(props.entrySet().stream().map(MoreProperties::propEntry));
        }
    }

    private static NavigableMap<String, String> attrs(Attributes attributes) {
        return sortedMap(attributes.entrySet().stream().map(MoreProperties::propEntry));
    }

    private static NavigableMap<String, NavigableMap<String, String>> sections(Map<String, Attributes> entries) {
        NavigableMap<String, NavigableMap<String, String>> sections = new TreeMap<>();
        entries.forEach((name, attributes) -> sections.put(name, attrs(attributes)));
        return sections;
    }
}
