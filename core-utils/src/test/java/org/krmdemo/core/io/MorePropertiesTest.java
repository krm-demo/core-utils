package org.krmdemo.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.lang.ObjectProps;

import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * A unit-test to verify the utility-class {@link MoreProperties}
 */
public class MorePropertiesTest {

    private static final Map<String, String> SAMPLE = Map.of("a.key", "value of a", "b.key", "value of b");

    @Test
    void testFromFileUrlAndResource() throws Exception {
        File file = Path.of("src/test/resources/props/sample.properties").toFile();
        assertThat(MoreProperties.propsMapFromFile(file)).containsExactlyEntriesOf(sortedSample());
        assertThat(MoreProperties.propsMapFromURL(file.toURI().toURL())).containsExactlyEntriesOf(sortedSample());
        assertThat(MoreProperties.propsMapResource("/props/sample.properties")).containsExactlyEntriesOf(sortedSample());
        assertThat(MoreProperties.propsMapResource("props/sample.properties")).as("without the leading '/'")
            .containsExactlyEntriesOf(sortedSample());
    }

    @Test
    void testBlankValuesAreSkipped(@TempDir Path tempDir) throws Exception {
        Path file = java.nio.file.Files.writeString(tempDir.resolve("blanks.properties"), """
            kept = value
            empty =
            spaces = \u0020\u0020
            """);
        assertThat(MoreProperties.propsMapFromFile(file.toFile())).as("like every map of MoreStreams")
            .containsExactly(Map.entry("kept", "value"));
    }

    @Test
    void testMissingOrUnreadableSourcesGiveNothing(@TempDir Path tempDir) throws Exception {
        assertThat(MoreProperties.propsMapFromFile(tempDir.resolve("missing.properties").toFile())).isEmpty();
        assertThat(MoreProperties.propsMapResource("/props/missing.properties")).isEmpty();
        URL missingUrl = tempDir.resolve("missing.properties").toUri().toURL();
        assertThat(MoreProperties.propsMapFromURL(missingUrl)).isEmpty();
        assertThat(MoreProperties.propsMapFromURL(BrokenResources.brokenUrl())).isEmpty();
    }

    @Test
    void testPropEntries() {
        assertThat(MoreProperties.propEntry(1, null)).isEqualTo(Map.entry("1", "null"));
        assertThat(MoreProperties.propEntry(Map.entry("k", 2))).isEqualTo(Map.entry("k", "2"));
        assertThat(MoreProperties.propEntryEsc("line.separator", "\n")).isEqualTo(Map.entry("line.separator", "\\n"));
        assertThat(MoreProperties.propEntryEsc(Map.entry("tab", "\t"))).isEqualTo(Map.entry("tab", "\\t"));
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(MoreProperties.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.io.MoreProperties");
    }

    private static Map<String, String> sortedSample() {
        return new java.util.TreeMap<>(SAMPLE);
    }
}
