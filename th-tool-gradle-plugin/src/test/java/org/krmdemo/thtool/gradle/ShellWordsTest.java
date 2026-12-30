package org.krmdemo.thtool.gradle;

import org.gradle.api.InvalidUserDataException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@link ShellWords}: {@code --args} split as bash would; and the version of the plugin from its jar */
class ShellWordsTest {

    @Test
    void wordsQuotesAndEscapes() {
        assertThat(ShellWords.split("  eval   '1 + 2'  ")).containsExactly("eval", "1 + 2");
        assertThat(ShellWords.split("a\\ b \"say \\\"hi\\\" \\\\ \\n\" 'it\\s'"))
            .containsExactly("a b", "say \"hi\" \\ \\n", "it\\s");
        assertThat(ShellWords.split("x''y \"\"")).containsExactly("xy", "");
        assertThat(ShellWords.split("")).isEmpty();
        assertThat(ShellWords.split("end\\")).as("a backslash at the end stays").containsExactly("end\\");
    }

    @Test
    void anUnclosedQuote() {
        assertThatThrownBy(() -> ShellWords.split("eval '1 + 2"))
            .isInstanceOf(InvalidUserDataException.class).hasMessage("the quote ' is not closed in --args: eval '1 + 2");
        assertThatThrownBy(() -> ShellWords.split("eval \"x"))
            .isInstanceOf(InvalidUserDataException.class).hasMessageStartingWith("the quote \" is not closed");
    }

    @Test
    void theVersionOfThePlugin() {
        assertThat(ThToolPlugin.pluginVersion(new ByteArrayInputStream("maven-project.version=1.2.3\n".getBytes())))
            .isEqualTo("1.2.3");
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("broken jar");
            }
        };
        assertThatThrownBy(() -> ThToolPlugin.pluginVersion(broken)).isInstanceOf(UncheckedIOException.class)
            .hasMessageStartingWith("could not read the version of the plugin ");
        assertThat(List.of(String.valueOf(ThToolPlugin.pluginVersion()))).as("from the jar or the build").hasSize(1);
    }
}
