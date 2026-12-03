package org.krmdemo.core.sysinfo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * A unit-test to verify {@link JarFileInfo}: the main attributes and the per-entry sections of a manifest
 */
public class JarFileInfoTest {

    @Test
    void testManifestMainAndSections(@TempDir Path tempDir) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Implementation-Title", "sample");
        Attributes section = new Attributes();
        section.putValue("Sealed", "true");
        manifest.getEntries().put("org/sample/", section);
        File jar = tempDir.resolve("sample.jar").toFile();
        try (OutputStream out = Files.newOutputStream(jar.toPath())) {
            new JarOutputStream(out, manifest).close();  // the manifest is all the jar needs
        }
        try (JarFile jarFile = new JarFile(jar)) {
            JarFileInfo info = new JarFileInfo(jarFile);
            assertThat(info.getManifestMain())
                .containsEntry("Manifest-Version", "1.0").containsEntry("Implementation-Title", "sample");
            assertThat(info.getManifestSections()).containsExactly(Map.entry("org/sample/", new java.util.TreeMap<>(Map.of("Sealed", "true"))));
        }
    }

    @Test
    void testUnreadableManifest(@TempDir Path tempDir) throws IOException {
        File jar = tempDir.resolve("empty.jar").toFile();
        new JarOutputStream(Files.newOutputStream(jar.toPath())).close();  // no manifest at all
        try (JarFile noManifest = new JarFile(jar);
             JarFile broken = new JarFile(jar) {
                 @Override
                 public Manifest getManifest() throws IOException {
                     throw new IOException("cannot read the manifest");
                 }
             }) {
            assertThat(new JarFileInfo(noManifest).getManifestMain()).isEmpty();
            assertThat(new JarFileInfo(broken).getManifestMain()).isEmpty();
            assertThat(new JarFileInfo(broken).getManifestSections()).isEmpty();
        }
        assertThatNullPointerException().isThrownBy(() -> new JarFileInfo(null));
    }
}
