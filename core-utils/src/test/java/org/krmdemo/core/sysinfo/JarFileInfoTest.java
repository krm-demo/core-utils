package org.krmdemo.core.sysinfo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link JarFileInfo} reads what a jar tells about itself: the manifest and the Maven projects packed in it.
 */
class JarFileInfoTest {

    @Test
    @DisplayName("the manifest and the Maven projects of a jar; blank values are left out")
    void manifestAndMavenProjects(@TempDir Path dir) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Implementation-Title", "sample");
        manifest.getMainAttributes().putValue("Implementation-Vendor", " ");   // blank: left out
        Attributes section = new Attributes();
        section.putValue("Sealed", "true");
        manifest.getEntries().put("org/sample/", section);
        Path jar = dir.resolve("sample.jar");
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream jarOut = new JarOutputStream(out, manifest)) {
            entry(jarOut, "META-INF/maven/org.sample/sample/pom.properties", "groupId=org.sample\nversion=1.2\n");
            entry(jarOut, "META-INF/maven/org.sample/sample/maven-project.properties",
                "maven-project.build-date-time=2026-12-03T10:00:00Z\nmaven-project.version=1.2\nempty=\n");
            entry(jarOut, "META-INF/maven/org.sample/sample/other.properties", "ignored=true\n");
            entry(jarOut, "org/sample/A.class", "not really a class");
        }

        JarFileInfo info = JarFileInfo.read(jar);

        assertThat(info.path()).isEqualTo(jar.toAbsolutePath().normalize());
        assertThat(info.sizeBytes()).isEqualTo(Files.size(jar));
        assertThat(info.lastModified()).isEqualTo(Files.getLastModifiedTime(jar).toInstant());
        assertThat(info.entriesCount()).as("the manifest and the four files").isEqualTo(5);
        assertThat(info.manifestMain()).containsExactly(
            Map.entry("Implementation-Title", "sample"), Map.entry("Manifest-Version", "1.0"));
        assertThat(info.manifestSections()).containsExactly(Map.entry("org/sample/", new TreeMap<>(Map.of("Sealed", "true"))));
        assertThat(info.mavenProjects()).as("pom.properties and maven-project.properties are merged")
            .containsExactly(Map.entry("org.sample:sample", new TreeMap<>(Map.of(
                "groupId", "org.sample", "version", "1.2",
                "maven-project.build-date-time", "2026-12-03T10:00:00Z", "maven-project.version", "1.2"))));
    }

    @Test
    @DisplayName("a jar without a manifest has empty manifest maps")
    void withoutManifest(@TempDir Path dir) throws IOException {
        Path jar = dir.resolve("empty.jar");
        new JarOutputStream(Files.newOutputStream(jar)).close();
        JarFileInfo info = JarFileInfo.read(jar);
        assertThat(info.manifestMain()).isEmpty();
        assertThat(info.manifestSections()).isEmpty();
        assertThat(info.mavenProjects()).isEmpty();
    }

    @Test
    @DisplayName("a file that is not a jar is an error with its path")
    void notAJar(@TempDir Path dir) throws IOException {
        Path text = Files.writeString(dir.resolve("text.jar"), "not a zip");
        assertThatThrownBy(() -> JarFileInfo.read(text))
            .isInstanceOf(UncheckedIOException.class).hasMessage("could not read the jar file '" + text + "'");
    }

    @Test
    @DisplayName("CuClassInfo gives the jar of a class, and null for a class outside of jars")
    void jarOfClass() {
        assertThat(new CuClassInfo(org.junit.jupiter.api.Test.class).getJarFileInfo().path().toString()).endsWith(".jar");
        assertThat(new CuClassInfo(JarFileInfoTest.class).getJarFileInfo()).as("a directory of classes").isNull();
        assertThat(new CuClassInfo(String.class).getJarFileInfo()).as("the runtime image of the JDK").isNull();
    }

    @Test
    @DisplayName("an entry that cannot be read is an error of the whole jar")
    void unreadableEntry(@TempDir Path dir) throws IOException {
        Path jar = dir.resolve("sample.jar");
        try (JarOutputStream jarOut = new JarOutputStream(Files.newOutputStream(jar))) {
            entry(jarOut, "META-INF/maven/g/a/pom.properties", "version=1\n");
        }
        try (JarFile broken = new JarFile(jar.toFile()) {
            @Override
            public synchronized java.io.InputStream getInputStream(java.util.zip.ZipEntry ze) throws IOException {
                throw new IOException("cannot read " + ze.getName());
            }
        }) {
            assertThatThrownBy(() -> JarFileInfo.read(broken, jar)).isInstanceOf(IOException.class)
                .hasMessage("cannot read META-INF/maven/g/a/pom.properties");
        }
    }

    private static void entry(JarOutputStream jarOut, String name, String content) throws IOException {
        jarOut.putNextEntry(new JarEntry(name));
        jarOut.write(content.getBytes(StandardCharsets.UTF_8));
        jarOut.closeEntry();
    }
}
