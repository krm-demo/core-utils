package org.krmdemo.thtool.maven;

import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@link RunMojo#split(String)}: a command line split like a shell does */
class RunMojoTest {

    @Test
    void words() throws Exception {
        assertThat(RunMojo.split("  eval   '1 + 2 * 3' ")).containsExactly("eval", "1 + 2 * 3");
        assertThat(RunMojo.split("eval '\"Hello, \" + cu.env(\"USER\", \"world\")'"))
            .containsExactly("eval", "\"Hello, \" + cu.env(\"USER\", \"world\")");
        assertThat(RunMojo.split("process \"my file.th\" --output=a\\ b.md \"q\\\"x\" ''"))
            .containsExactly("process", "my file.th", "--output=a b.md", "q\"x", "");
        assertThat(RunMojo.split("")).isEmpty();
    }

    @Test
    void unclosedQuote() {
        assertThatThrownBy(() -> RunMojo.split("eval '1 + 2"))
            .isInstanceOf(MojoExecutionException.class).hasMessageContaining("quote ' is not closed");
    }
}
