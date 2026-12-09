package org.krmdemo.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.lang.ObjectProps;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * A unit-test to verify the utility-class {@link CuResources}
 */
public class CuResourcesTest {

    @Test
    void testResourceAsText() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(
            () -> CuResources.resourceAsText(null));
        assertThatIllegalArgumentException().isThrownBy(
            () -> CuResources.resourceAsText("some-unknown-resource")
        ).withMessageContaining("could not locate the resource by path 'some-unknown-resource'");
        assertThat(CuResources.resourceAsText("vars/var-aaa.json")).isEqualToIgnoringWhitespace("""
            {
              "a": "the value of property 'a'",
              "b": "the value of property 'b'",
              "c": {
                "d": "the value of property 'c.d'",
                "e": "the value of property 'c.e'"
              },
              "seq" : ["1", "2", "3"]
            }""");
    }

    @Test
    void testResourceAsTextOpt() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(
            () -> CuResources.resourceAsText(null));
    }

    @Test
    void testResourceAsTextList() {
    }

    @Test
    void testResourceThatCannotBeRead() {
        BrokenResources.withBrokenResource(() -> {
            assertThatIllegalArgumentException().isThrownBy(() -> CuResources.resourceAsText(BrokenResources.BROKEN))
                .withMessageStartingWith("could not load the resource by path 'broken/resource.txt'")
                .withRootCauseInstanceOf(IOException.class);
            return null;
        });
    }

    @Test
    void testCopyResourceToFileErrors(@TempDir Path tempDir) throws IOException {
        File aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory").toFile();
    }

    @Test
    void testCopyResourceToDirErrors(@TempDir Path tempDir) throws IOException {
        File aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory").toFile();
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(CuResources.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.io.CuResources");
    }
}
