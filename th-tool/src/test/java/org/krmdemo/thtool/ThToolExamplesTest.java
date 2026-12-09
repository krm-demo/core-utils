package org.krmdemo.thtool;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** {@link ThToolExamples}: the parts of an example and the words of a command line */
class ThToolExamplesTest {

    @Test
    void partsOfAnExample() {
        ThToolExamples.Example simple = ThToolExamples.ALL.getFirst();
        assertThat(simple.setup()).isEmpty();
        assertThat(simple.argsLine()).isEqualTo("eval '1 + 2 * 3'");
        assertThat(simple.args()).containsExactly("eval", "1 + 2 * 3");

        ThToolExamples.Example withFiles = ThToolExamples.ALL.stream()
            .filter(ex -> ex.command().contains("process hello.txt")).findFirst().orElseThrow();
        assertThat(withFiles.setup()).isEqualTo("echo 'Hello, [(${cu.env(\"USER\", \"world\")})]!' > hello.txt");
        assertThat(withFiles.args()).containsExactly("process", "hello.txt");
    }

    @Test
    void everyExampleHasArguments() {
        for (ThToolExamples.Example ex : ThToolExamples.ALL) {
            assertThat(ex.args()).as(ex.command()).isNotEmpty();
            assertThat(ex.setup() + (ex.setup().isEmpty() ? "" : ex.joiner()) + "th-tool " + ex.argsLine())
                .isEqualTo(ex.command());
        }
    }

    @Test
    void shellWords() {
        assertThat(ThToolExamples.shellWords("  eval   '1 + 2' ")).containsExactly("eval", "1 + 2");
        assertThat(ThToolExamples.shellWords("eval 'cu.latex(\"e^{i\\\\pi}\")'"))
            .containsExactly("eval", "cu.latex(\"e^{i\\\\pi}\")");
        assertThat(ThToolExamples.shellWords("a\\ b \"q\\\"x\\\\y\\z\" ''"))
            .containsExactly("a b", "q\"x\\y\\z", "");
        assertThat(ThToolExamples.shellWords("")).isEmpty();
        assertThatThrownBy(() -> ThToolExamples.shellWords("eval \"1"))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("quote \" is not closed");
    }
}
