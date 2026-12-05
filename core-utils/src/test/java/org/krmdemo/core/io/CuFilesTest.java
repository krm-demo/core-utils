package org.krmdemo.core.io;

import org.krmdemo.core.lang.ObjectProps;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Stream;

import static java.util.stream.Stream.concat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.krmdemo.core.io.CuFiles.copyFile;
import static org.krmdemo.core.io.CuFiles.imageFileData64;
import static org.krmdemo.core.io.CuFiles.loadFileAsBytes;
import static org.krmdemo.core.io.CuFiles.loadFileAsText;
import static org.krmdemo.core.io.CuFiles.loadFileLines;
import static org.krmdemo.core.io.CuFiles.pathParts;
import static org.krmdemo.core.io.CuFiles.pathPartsList;
import static org.krmdemo.core.io.CuFiles.pathPartsStr;
import static org.krmdemo.core.io.CuFiles.saveFileContent;
import static org.krmdemo.core.text.CuStrings.multiLine;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * A unit-test to verify the utility-class {@link CuFiles}
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class CuFilesTest {

    private final static Path PATH_TO_SAVE =
        Paths.get(".", "build", "test-dir-1", "test-dir-2", "test-file.txt");

    private final static Path PATH_TO_COPY =
        Paths.get(".", "build", "test-dir-1", "test-dir-to-copy", "test-file-copy.txt");

    @Test
    @Order(1)
    @DisplayName("Checking CuFiles.saveFileContent(...)")
    void testSave(TestInfo testInfo) {
        final File fileToSave = PATH_TO_SAVE.toFile();
        final String contentToSave = fileContent(testInfo);
        assertThat(contentToSave).contains("CuFiles.saveFileContent");
        saveFileContent(fileToSave, contentToSave);
        assertThat(fileToSave.exists()).isTrue();
        assertThat(fileToSave.isFile()).isTrue();
        assertThat(loadFileAsText(fileToSave)).isEqualTo(contentToSave);
    }

    @Test
    @Order(2) // <-- here we assumed that test-file has been already created
    @DisplayName("Checking CuFiles.copyFile(...)")
    void testCopy() {
        final File fileSource = PATH_TO_SAVE.toFile();
        final File fileTarget = PATH_TO_COPY.toFile();
        copyFile(fileSource, fileTarget);
        assertThat(loadFileAsText(fileTarget)).isEqualTo(loadFileAsText(fileSource));
    }

    @Test
    void testPathParts() {
        assertThat(pathPartsStr(PATH_TO_SAVE)).isEqualTo(nativePaths("./build/test-dir-1/test-dir-2/test-file.txt"));
        assertThat(pathPartsList(PATH_TO_SAVE)).hasSize(5);
    }

    @Test
    void testImageFileData64() {
        assertThat(imageFileData64(
                Paths.get("./src/test/resources/jpeg-samples/NYC-Downtown.jpeg").toFile())
            ).hasSize(827_358);
        assertThat(imageFileData64(
                Paths.get("./src/test/resources/jpeg-samples/NYC-Liberty.jpg").toFile())
            ).hasSize(632_646);
        assertThatIllegalArgumentException().isThrownBy(
            () -> imageFileData64(Paths.get("./build.gradle.kts").toFile())
        ).withMessage(nativePaths("could not detect the mime-type of file './build.gradle.kts' by extension '.kts'"));
    }

    @Test
    @SuppressWarnings("DataFlowIssue")
    void testLoadFileAsText() {
        assertThatIllegalStateException().isThrownBy(() -> loadFileAsText((File)null))
            .withMessage("could not load the file << NULL >> as text, because it does not exist or it's not a normal file");
        assertThatIllegalStateException().isThrownBy(() -> loadFileAsText("./build"))
            .withMessage(nativePaths("could not load the file './build' as text, because it does not exist or it's not a normal file"));
        assertThatIllegalStateException().isThrownBy(() -> loadFileAsText("./build/classes/java/main/org/krmdemo/core/CoreUtilsMain.class"))
            .withMessageEndingWith("because of IOException");

    }

    @Test
    @SuppressWarnings("DataFlowIssue")
    void testLoadFileAsBytes() {
        assertThatIllegalStateException().isThrownBy(() -> loadFileAsBytes(null))
            .withMessage("could not load the file << NULL >> as bytes, because it does not exist or it's not a normal file");
        assertThatIllegalStateException().isThrownBy(() -> loadFileAsBytes(Paths.get("./build").toFile()))
            .withMessage(nativePaths("could not load the file './build' as bytes, because it does not exist or it's not a normal file"));

        File licenseFile = Paths.get("../LICENSE").toFile();
        try (MockedStatic<Files> mockFiles = mockStatic(Files.class)) {
            mockFiles.when(() -> Files.readAllBytes(any())).thenThrow(new IOException("test IOException"));
            assertThatIllegalStateException().isThrownBy(() -> loadFileAsBytes(licenseFile))
                .withMessage(nativePaths("could not load the file '../LICENSE' as bytes, because of IOException"));
        }
        byte[] contentBytes = loadFileAsBytes(licenseFile);
        List<String> contentLines = loadFileLines(licenseFile.toPath());
        byte[] contentLinesBytes = concat(
            contentLines.stream(),
            Stream.of("")  // <-- the last lines-separator is lost when loading as lines
        ).collect(multiLine()).getBytes();
        // the lines are joined with the line separator of the system: \r\n on Windows
        assertThat(new String(contentBytes, java.nio.charset.StandardCharsets.UTF_8))
            .isEqualToNormalizingNewlines(new String(contentLinesBytes, java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    @SuppressWarnings("DataFlowIssue")
    void testLoadFileLines() {
        assertThatIllegalStateException().isThrownBy(() -> loadFileLines(null))
            .withMessage("the path to file to load lines MUST NOT be null");
        assertThatIllegalStateException().isThrownBy(() -> loadFileLines(Paths.get("src/test/resources/jpeg-samples/NYC-Liberty.jpg")))
            .withMessage(nativePaths("could not load the file 'src/test/resources/jpeg-samples/NYC-Liberty.jpg' as list of lines"));

    }

    private static String fileContent(TestInfo testInfo) {
        return String.format("""
            ... this file is saved during JUnit-test: ...
            - displayName = '%s';
            - testClass is %s;
            - testMethods is %s
            """,
            testInfo.getDisplayName(),
            testInfo.getTestClass(),
            testInfo.getTestMethod());
    }

    @Test
    void testEncodeBase64AndImageTypes(@TempDir Path tempDir) throws IOException {
        assertThat(CuFiles.encodeBase64("core-utils")).isEqualTo("Y29yZS11dGlscw==");
        for (String[] extAndPrefix : new String[][] {
                {"png", "data:image/png;base64,"}, {"GIF", "data:image/gif;base64,"}, {"svg", "data:image/svg+xml;base64,"}}) {
            File image = Files.write(tempDir.resolve("image." + extAndPrefix[0]), new byte[] {1, 2, 3}).toFile();
            assertThat(imageFileData64(image)).isEqualTo(extAndPrefix[1] + "AQID");
        }
    }

    @Test
    void testSaveFileContentErrors(@TempDir Path tempDir) throws IOException {
        assertThatIllegalStateException().isThrownBy(() -> saveFileContent(null, "x"))
            .withMessage("could not save the file content, because fileToSave is null");
        File aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory").toFile();
        assertThatIllegalStateException().isThrownBy(() -> saveFileContent(new File(aFile, "under-a-file.txt"), "x"))
            .withMessageStartingWith("could not save the content into the file")
            .withCauseInstanceOf(IOException.class);
    }

    @Test
    void testSaveAndCopyWithoutParent() {
        File noParent = new File("save-without-parent-" + System.nanoTime() + ".txt");
        File copied = new File("copy-without-parent-" + System.nanoTime() + ".txt");
        try {
            saveFileContent(noParent, "in the current directory");
            copyFile(noParent, copied);
            assertThat(copied).hasContent("in the current directory");
        } finally {
            assertThat(CuFiles.removeSilent(noParent)).isEqualTo(1);
            assertThat(CuFiles.removeSilent(copied)).isEqualTo(1);
        }
    }

    @Test
    void testCopyFileErrors(@TempDir Path tempDir) throws IOException {
        assertThatIllegalStateException().isThrownBy(() -> copyFile(null, tempDir.resolve("x").toFile()))
            .withMessage("could not copy the file << NULL >> because it's not a normal file");
        assertThatIllegalStateException().isThrownBy(() -> copyFile(tempDir.toFile(), tempDir.resolve("x").toFile()))
            .withMessage("could not copy the file '%s' because it's not a normal file", tempDir.toFile());
        File aFile = Files.writeString(tempDir.resolve("a-file"), "content").toFile();
        assertThatIllegalStateException().isThrownBy(() -> copyFile(aFile, null))
            .withMessage("could not copy the file '%s' because the target file is null", aFile);
        assertThatIllegalStateException().isThrownBy(() -> copyFile(aFile, new File(aFile, "under-a-file")))
            .withMessageContaining("because of IOException")
            .withCauseInstanceOf(IOException.class);
    }

    @Test
    void testRemovePathSilent(@TempDir Path tempDir) throws IOException {
        assertThat(CuFiles.removePathSilent(null)).isFalse();
        assertThat(CuFiles.removePathSilent(tempDir.resolve("does-not-exist"))).isFalse();
        Path file = Files.writeString(tempDir.resolve("file.txt"), "x");
        assertThat(CuFiles.removePathSilent(file)).isTrue();
        Path notEmpty = Files.createDirectories(tempDir.resolve("not-empty"));
        Files.writeString(notEmpty.resolve("inside.txt"), "x");
        assertThat(CuFiles.removePathSilent(notEmpty)).as("a directory that is not empty stays").isFalse();
        assertThat(notEmpty).exists();
    }

    @Test
    void testRemoveSilent(@TempDir Path tempDir) throws IOException {
        assertThat(CuFiles.removeSilent(null)).isEqualTo(-1);
        assertThat(CuFiles.removeSilent(tempDir.resolve("does-not-exist").toFile())).isZero();
        Path dir = Files.createDirectories(tempDir.resolve("dir/sub"));
        Files.writeString(dir.resolve("a.txt"), "a");
        Files.writeString(dir.getParent().resolve("b.txt"), "b");
        assertThat(CuFiles.removeSilent(dir.getParent().toFile()))
            .as("dir, dir/sub, dir/sub/a.txt and dir/b.txt").isEqualTo(4);
        assertThat(dir.getParent()).doesNotExist();
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)  // POSIX permissions
    void testRemoveSilentFileInReadOnlyDir(@TempDir Path tempDir) throws IOException {
        Path readOnly = Files.createDirectories(tempDir.resolve("read-only"));
        Path file = Files.writeString(readOnly.resolve("stays.txt"), "x");
        Files.setPosixFilePermissions(readOnly, PosixFilePermissions.fromString("r-x------"));
        try {
            assumeFalse(Files.isWritable(readOnly), "running as a user who can write anywhere (root)");
            assertThat(CuFiles.removeSilent(file.toFile())).as("the file cannot be deleted").isZero();
            assertThat(file).exists();
        } finally {
            Files.setPosixFilePermissions(readOnly, PosixFilePermissions.fromString("rwx------"));
        }
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)  // POSIX permissions
    void testRemoveSilentWithoutPermission(@TempDir Path tempDir) throws IOException {
        Path locked = Files.createDirectories(tempDir.resolve("locked"));
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
        try {
            assumeFalse(Files.isReadable(locked), "running as a user who can read anything (root)");
            assertThat(CuFiles.removeSilent(locked.toFile())).as("the directory cannot be listed").isEqualTo(-2);
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    // --------------------------------------------------------------------------------------------

    @Test
    void testCreationIsProhibited() {
        UnsupportedOperationException uoEx = assertThrows(UnsupportedOperationException.class,
            () -> ObjectProps.newInstance(CuFiles.class)
        );
        assertThat(uoEx.getMessage()).isEqualTo(
            "Cannot instantiate utility-class org.krmdemo.core.io.CuFiles");
    }

    /** the message as this system writes its paths: {@code .\\build} on Windows */
    private static String nativePaths(String message) {
        return message.replace('/', java.io.File.separatorChar);
    }
}
