package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.krmdemo.thtool.ThymeleafToolCtx;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link FilesHelper}.
 */
public class FilesHelperTest {

    @TempDir
    Path dir;

    @Test
    void testListAndReadJson() throws IOException {
        Files.createDirectories(dir.resolve("docs/icons"));
        Files.writeString(dir.resolve("docs/fft.json"), "{\"id\":\"fft\",\"title\":{\"en\":{\"full\":\"FFT\"}}}");
        Files.writeString(dir.resolve("docs/chebyshev.json"), "{\"id\":\"chebyshev\",\"featured\":true}");
        Files.writeString(dir.resolve("docs/fft.en.md"), "# FFT");
        Files.writeString(dir.resolve("docs/icons/fft.svg"), "<svg/>");

        FilesHelper files = new FilesHelper(dir);
        assertThat(files.list("docs/*.json")).containsExactly("docs/chebyshev.json", "docs/fft.json");
        assertThat(files.list("docs/**/*.svg")).containsExactly("docs/icons/fft.svg");
        assertThat(files.exists("docs/fft.en.md")).isTrue();
        assertThat(files.text("docs/fft.en.md")).isEqualTo("# FFT");

        var all = files.jsonAll("docs/*.json");
        assertThat(all).extracting(m -> m.get("id")).containsExactly("chebyshev", "fft");
        assertThat(all.get(0)).containsEntry(FilesHelper.FILE_KEY, "docs/chebyshev.json");
        @SuppressWarnings("unchecked")
        var title = (Map<String, Map<String, Object>>) all.get(1).get("title");
        assertThat(title.get("en")).containsEntry("full", "FFT");
    }

    @Test
    void testErrorsAndDefaults() throws IOException {
        FilesHelper files = new FilesHelper(dir);
        Files.writeString(dir.resolve("bad.json"), "{not json");
        assertThat(files.exists("nothing.txt")).isFalse();
        assertThatThrownBy(() -> files.text("nothing.txt"))
            .isInstanceOf(UncheckedIOException.class).hasMessageContaining("nothing.txt");
        assertThatThrownBy(() -> files.json("bad.json"))
            .isInstanceOf(UncheckedIOException.class).hasMessageContaining("bad.json");
        assertThatThrownBy(() -> new FilesHelper(dir.resolve("no-such-dir")).list("*.json"))
            .isInstanceOf(UncheckedIOException.class).hasMessageContaining("*.json");

        assertThat(new FilesHelper().list("no-such-dir/*.none")).isEmpty();   // relative to the working directory
        ThymeleafToolCtx ctx = new ThymeleafToolCtx();
        FilesHelper.register(ctx);
        assertThat(ctx.getVariable(FilesHelper.VAR_NAME__HELPER)).isInstanceOf(FilesHelper.class);
    }
}
