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
 * A unit-test to verify the utility-class {@link Resources}
 */
public class ResourcesTest {

    @Test
    void testResourceAsText() {
        assertThatExceptionOfType(NullPointerException.class).isThrownBy(
            () -> Resources.resourceAsText(null));
        assertThatIllegalArgumentException().isThrownBy(
            () -> Resources.resourceAsText("some-unknown-resource")
        ).withMessageContaining("could not locate the resource by path 'some-unknown-resource'");
        assertThat(Resources.resourceAsText("vars/var-aaa.json")).isEqualToIgnoringWhitespace("""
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
            () -> Resources.resourceAsText(null));
        assertThat(Resources.resourceAsTextOpt("some-unknown-resource")).isEmpty();
        Optional<String> textOpt = Resources.resourceAsTextOpt("vars/var-bbb.json");
        assertThat(textOpt.orElseThrow()).isEqualToIgnoringWhitespace("""
            [
              {
                "a": "the value of property '[0].a'",
                "b": "the value of property '[0].b'"
              },
              "the value of element '[1]'",
              "the value of element '[2]'",
              [
                "the value of element '[3][0]'",
                "the value of element '[3][1]'"
              ]
            ]""");
    }

    @Test
    void testResourceAsTextList() {
        List<String> textList = Resources.resourceAsTextList(
            "vars/var-aaa.json", "some-unknown-resource", "vars/var-bbb.json");
        assertThat(textList).hasSize(2);
    }

    @Test
    void testResourceThatCannotBeRead() {
        BrokenResources.withBrokenResource(() -> {
            assertThatIllegalArgumentException().isThrownBy(() -> Resources.resourceAsText(BrokenResources.BROKEN))
                .withMessageStartingWith("could not load the resource by path 'broken/resource.txt'")
                .withRootCauseInstanceOf(IOException.class);
            assertThat(Resources.resourceAsTextOpt(BrokenResources.BROKEN)).isEmpty();
            assertThat(Resources.resourceAsTextList(BrokenResources.BROKEN, "vars/var-aaa.json")).hasSize(1);
            return null;
        });
    }

    @Test
    void testCopyResourceToFile(@TempDir Path tempDir) {
        File target = tempDir.resolve("new/dirs/copy.json").toFile();
        Resources.copyResourceToFile("vars/var-aaa.json", target);
        assertThat(target).hasContent(Resources.resourceAsText("vars/var-aaa.json"));

        Resources.copyResourceToFile("vars/var-bbb.json", target);  // an existing file is replaced
        assertThat(target).hasContent(Resources.resourceAsText("vars/var-bbb.json"));

        File noParent = new File("copy-without-parent-" + System.nanoTime() + ".json");
        try {
            Resources.copyResourceToFile("vars/var-aaa.json", noParent);  // relative, in the current directory
            assertThat(noParent).exists();
        } finally {
            assertThat(noParent.delete()).isTrue();
        }
    }

    @Test
    void testCopyResourceToFileErrors(@TempDir Path tempDir) throws IOException {
        assertThatIllegalStateException().isThrownBy(() -> Resources.copyResourceToFile("vars/var-aaa.json", null))
            .withMessageContaining("the target file is null");
        assertThatIllegalStateException().isThrownBy(() -> Resources.copyResourceToFile("vars/var-aaa.json", tempDir.toFile()))
            .withMessageContaining("is a directory");
        assertThatIllegalArgumentException().isThrownBy(
                () -> Resources.copyResourceToFile("some-unknown-resource", tempDir.resolve("x").toFile()))
            .withMessageStartingWith("could not locate the resource by path 'some-unknown-resource'");
        File aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory").toFile();
        assertThatIllegalStateException().isThrownBy(
                () -> Resources.copyResourceToFile("vars/var-aaa.json", new File(aFile, "under-a-file.json")))
            .withMessageStartingWith("could not copy the resource by path 'vars/var-aaa.json'")
            .withCauseInstanceOf(IOException.class);
    }

    @Test
    void testCopyResourceToDir(@TempDir Path tempDir) {
        File targetDir = tempDir.resolve("new/dir").toFile();
        Resources.copyResourceToDir("vars/var-aaa.json", targetDir);
        assertThat(new File(targetDir, "var-aaa.json")).hasContent(Resources.resourceAsText("vars/var-aaa.json"));
    }

    @Test
    void testCopyResourceFromJarToDir(@TempDir Path tempDir) {
        // a resource inside a jar (here: a class of JUnit) has no file-system path, only a name
        Resources.copyResourceToDir("org/junit/jupiter/api/Test.class", tempDir.toFile());
        assertThat(tempDir.resolve("Test.class")).isNotEmptyFile();
    }

    @Test
    void testCopyResourceToDirErrors(@TempDir Path tempDir) throws IOException {
        assertThatIllegalStateException().isThrownBy(() -> Resources.copyResourceToDir("vars/var-aaa.json", null))
            .withMessageContaining("the target directory is null");
        File aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory").toFile();
        assertThatIllegalStateException().isThrownBy(() -> Resources.copyResourceToDir("vars/var-aaa.json", aFile))
            .withMessageContaining("is not a directory");
        assertThatIllegalArgumentException().isThrownBy(
                () -> Resources.copyResourceToDir("some-unknown-resource", tempDir.toFile()))
            .withMessageStartingWith("could not locate the resource by path 'some-unknown-resource'");
        assertThatIllegalStateException().isThrownBy(
                () -> Resources.copyResourceToDir("vars/var-aaa.json", new File(aFile, "sub-dir")))
            .withMessageStartingWith("could not copy the resource by path 'vars/var-aaa.json'")
            .withCauseInstanceOf(IOException.class);
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(Resources.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.io.Resources");
    }
}
