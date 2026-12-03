package org.krmdemo.core.dump;

import com.fasterxml.jackson.databind.node.MissingNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.lang.ObjectProps;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Edge cases of {@link Dump} and {@link Layout}: escaping, scalars at the root, missing nodes,
 * SVG with CSS classes, saving, printing; and the small helpers {@link DumpUtils} and {@link StringBuilderOut}.
 */
public class DumpEdgeCasesTest {

    @Test
    void testJsonEscapesEveryControlCharacter() {
        String raw = "q\" b\\ n\n r\r t\t b\b f\f nul\u0000 ls\u2028 ps\u2029";
        assertThat(Dump.json(raw).text())
            .isEqualTo("\"q\\\" b\\\\ n\\n r\\r t\\t b\\b f\\f nul\\u0000 ls\\u2028 ps\\u2029\"");
    }

    @Test
    void testYamlQuotesInvisibleCharacters() {
        // in the middle: at the end, U+2028 and U+2029 would already count as trailing whitespace
        for (String raw : List.of("s\u0001oh", "d\u007fel", "l\u2028s", "p\u2029s", "b\ufeffom")) {
            assertThat(Dump.yaml(Map.of("k", raw)).text()).as(raw).startsWith("k: \"");
        }
        assertThat(Dump.yaml(Map.of("k", "plain")).text()).isEqualTo("k: plain");
    }

    @Test
    void testScalarsAndEmptyContainers() {
        assertThat(Dump.yaml("just text").text()).isEqualTo("just text");
        assertThat(Dump.yaml(42).text()).isEqualTo("42");
        assertThat(Dump.yaml(List.of()).text()).isEqualTo("[]");
        Map<String, Object> empties = new LinkedHashMap<>();
        empties.put("list", List.of());
        empties.put("map", Map.of());
        assertThat(Dump.yaml(empties).text()).isEqualTo("list: []\nmap: {}");
        MissingNode missing = MissingNode.getInstance();
        assertThat(Dump.toTree(missing)).isSameAs(missing);
        assertThat(Dump.json(missing).text()).isEqualTo("null");
        assertThat(Dump.yaml(missing).text()).isEqualTo("null");
    }

    @Test
    void testSvgTitlesAndCssClasses() {
        Dump dump = Dump.json(Map.of("key", "value"));
        assertThat(dump.syntax()).isEqualTo(Dump.Syntax.JSON);
        assertThat(dump.svg()).contains("aria-label=\"JSON dump\"");
        assertThat(dump.terminal(null).svg()).contains("aria-label=\"JSON dump\"");
        assertThat(dump.terminal("$ cat key.json").svg()).contains("aria-label=\"$ cat key.json\"");
        assertThat(dump.theme(Theme.LIGHT.withMode(Theme.Mode.CSS_CLASSES)).svg())
            .contains("<tspan class=\"" + Theme.cssClass(Token.Kind.KEY) + "\">");
    }

    @Test
    void testSave(@TempDir Path tempDir) throws IOException {
        Dump dump = Dump.yaml(Map.of("a", 1));
        assertThat(dump.save(tempDir.resolve("new/dir/a.htm"))).content().contains("<html").contains("a.htm");
        assertThat(dump.save(tempDir.resolve("a.yaml"))).hasContent("a: 1\n");
        Path aFile = Files.writeString(tempDir.resolve("a-file"), "not a directory");
        assertThatExceptionOfType(UncheckedIOException.class).isThrownBy(() -> dump.save(aFile.resolve("x.txt")))
            .withMessageStartingWith("could not save the dump into ");
    }

    @Test
    void testPrintAndToString() {
        StringBuilderOut out = StringBuilderOut.create();
        Dump dump = Dump.json(List.of(1, 2));
        dump.print(out);
        assertThat(out.toString()).isEqualTo(dump.text() + System.lineSeparator());
        assertThat(dump).hasToString(dump.text());

        StringBuilderOut colored = StringBuilderOut.create();
        dump.print(colored, true);
        assertThat(colored.toString()).isEqualTo(dump.ansi() + System.lineSeparator()).contains("\u001b[");
    }

    @Test
    void testColorsOnlyForSystemOutOfAConsole() {
        PrintStream other = StringBuilderOut.create();
        assertThat(Dump.colored(System.out, true, null)).isTrue();
        assertThat(Dump.colored(System.out, false, null)).as("not a console").isFalse();
        assertThat(Dump.colored(System.out, true, "1")).as("NO_COLOR is set").isFalse();
        assertThat(Dump.colored(other, true, null)).as("not System.out").isFalse();
    }

    @Test
    void testDumpUtils() {
        assertThat(DumpUtils.dumpAsJsonSvg(Map.of("a", 1))).startsWith("<svg").isEqualTo(Dump.json(Map.of("a", 1)).svg());
        assertThat(DumpUtils.dumpAsYamlHtml(Map.of("a", 1))).isEqualTo(Dump.yaml(Map.of("a", 1)).html());
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(DumpUtils.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.dump.DumpUtils");
    }

    @Test
    void testStringBuilderOutIsACharSequence() {
        StringBuilderOut out = StringBuilderOut.create();
        out.print("hello");
        assertThat(out.length()).isEqualTo(5);
        assertThat(out.charAt(1)).isEqualTo('e');
        assertThat(out.subSequence(1, 3)).hasToString("el");
    }
}
