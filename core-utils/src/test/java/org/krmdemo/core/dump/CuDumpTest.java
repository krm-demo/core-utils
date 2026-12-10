package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CuDumpTest {

    static Map<String, Object> sample() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", "core-utils");
        map.put("version", 21.3);
        map.put("released", true);
        map.put("parent", null);
        map.put("tags", List.of("json", "yaml"));
        map.put("owner", Map.of("login", "krm-demo"));
        return map;
    }

    /** the same bytes on every system: the id of an SVG is a hash of it, and the pictures of the docs are committed */
    @Test
    void svgHasTheSameLineEndsOnEverySystem() {
        for (String title : new String[] {null, "", "sample as JSON"}) {
            String svg = CuDump.json(java.util.Map.of("a", 1)).terminal(title).svg();
            assertThat(svg).as("title %s", title).doesNotContain("\r");
        }
        assertThat(CuAnsi.of("\u001b[1mbold\u001b[0m\nnext").terminal("t").svg()).doesNotContain("\r");
    }

    @Test
    void jsonText_keepsTypes() {
        assertThat(CuDump.json(sample()).text()).isEqualTo("""
            {
              "name": "core-utils",
              "version": 21.3,
              "released": true,
              "parent": null,
              "tags": [
                "json",
                "yaml"
              ],
              "owner": {
                "login": "krm-demo"
              }
            }""");
    }

    @Test
    void yamlText_keepsTypes() {
        assertThat(CuDump.yaml(sample()).text()).isEqualTo("""
            name: core-utils
            version: 21.3
            released: true
            parent: null
            tags:
            - json
            - yaml
            owner:
              login: krm-demo""");
    }

    @Test
    void jsonText_isValidJson() throws Exception {
        Map<String, Object> tricky = new LinkedHashMap<>();
        tricky.put("quote", "say \"hi\"");
        tricky.put("multi", "line1\nline2\ttab \\ slash");
        tricky.put("control", "bell\u0007");
        String json = CuDump.json(tricky).text();
        assertThat(json).contains("\"say \\\"hi\\\"\"", "\"line1\\nline2\\ttab \\\\ slash\"", "\"bell\\u0007\"");
        Map<?, ?> back = CuDump.MAPPER.readValue(json, Map.class);
        assertThat(back).isEqualTo(tricky);
    }

    @Test
    void jsonText_emptyContainersAndScalars() {
        assertThat(CuDump.json(Map.of()).text()).isEqualTo("{}");
        assertThat(CuDump.json(List.of()).text()).isEqualTo("[]");
        assertThat(CuDump.json(42).text()).isEqualTo("42");
        assertThat(CuDump.json("x").text()).isEqualTo("\"x\"");
        assertThat(CuDump.json(null).text()).isEqualTo("null");
        assertThat(CuDump.json(LocalDate.of(2026, 12, 3)).text()).isEqualTo("\"2026-12-03\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " lead", "trail ", "true", "No", "null", "~", "007", "1.5", "-3", "0x1F", ".inf",
        "2026-12-03", "- dash", "a: b", "x #comment", "key:", "#hash", "&anchor", "*alias", "!tag", "{a}", "[a]",
        "'single", "\"double", "line1\nline2", "y", "N"})
    void yaml_quotesWhatWouldBeMisread(String value) {
        assertThat(Layout.yamlNeedsQuotes(value)).isTrue();
        assertThat(CuDump.yaml(Map.of("k", value)).text()).startsWith("k: \"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"plain", "core-utils", "a:b", "x#y", "hello world", "v21.30", "C:\\dir", "ümlaut", "1.2.3"})
    void yaml_leavesPlainStringsAlone(String value) {
        assertThat(Layout.yamlNeedsQuotes(value)).isFalse();
        assertThat(CuDump.yaml(Map.of("k", value)).text()).isEqualTo("k: " + value);
    }

    @Test
    void yaml_nestedSequencesAndMappings() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("list-of-obj", List.of(Map.of("a", 1), Map.of("b", List.of(1, 2))));
        map.put("matrix", List.of(List.of(1, 2), List.of()));
        map.put("empty", Map.of());
        assertThat(CuDump.yaml(map).text()).isEqualTo("""
            list-of-obj:
            - a: 1
            - b:
              - 1
              - 2
            matrix:
            - - 1
              - 2
            - []
            empty: {}""");
    }

    @Test
    void html_escapesMarkup() {
        String html = CuDump.json(Map.of("k", "a\"b<c>&")).html();
        assertThat(html)
            .startsWith("<pre class=\"cu-dump cu-dump-json cu-dump-theme-light\" style=\"background:#ffffff;")
            .contains("<span style=\"color:#008000\">a\\&quot;b&lt;c&gt;&amp;</span>")
            .endsWith("</pre>")
            .doesNotContain("<c>");
    }

    @Test
    void html_cssVariablesAndClasses() {
        CuDump dump = CuDump.json(Map.of("k", 1));
        assertThat(dump.theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_VARS)).html())
            .contains("background:var(--cu-dump-bg,#ffffff)")
            .contains("<span style=\"color:var(--cu-dump-key,#000080)\">k</span>")
            .contains("<span style=\"color:var(--cu-dump-number,#1750eb)\">1</span>");
        assertThat(dump.theme(DumpTheme.LIGHT.withMode(DumpTheme.Mode.CSS_CLASSES)).html()).isEqualTo("""
            <pre class="cu-dump cu-dump-json cu-dump-theme-light"><span class="cu-dump-punct">{</span>
              <span class="cu-dump-punct">&quot;</span><span class="cu-dump-key">k</span>\
            <span class="cu-dump-punct">&quot;:</span> <span class="cu-dump-number">1</span>
            <span class="cu-dump-punct">}</span></pre>""");
        assertThat(dump.theme(DumpTheme.PLAIN).html()).doesNotContain("<span");
    }

    @Test
    void ansi_colorsTokensButNotSpaces() {
        assertThat(CuDump.json(Map.of("a", true)).ansi()).isEqualTo(
            "\u001B[90m{\u001B[0m\n" +
            "  \u001B[90m\"\u001B[0m\u001B[34ma\u001B[0m\u001B[90m\":\u001B[0m \u001B[35mtrue\u001B[0m\n" +
            "\u001B[90m}\u001B[0m");
        assertThat(CuDump.json(Map.of("a", true)).theme(DumpTheme.PLAIN).ansi()).isEqualTo("{\n  \"a\": true\n}");
    }

    @ParameterizedTest
    @CsvSource({"JSON,false", "YAML,false", "JSON,true", "YAML,true"})
    void svg_isWellFormedXml(CuDump.Syntax syntax, boolean terminal) throws Exception {
        Map<String, Object> tricky = Map.of("<tag>", "a & b \"c\" 'd'");
        CuDump dump = CuDump.of(syntax, tricky).theme(DumpTheme.DARK);
        String svg = (terminal ? dump.terminal("$ cat x.json") : dump).svg();
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertThat(doc.getDocumentElement().getTagName()).isEqualTo("svg");
        assertThat(doc.getDocumentElement().getTextContent()).contains("<tag>", "a & b");
        assertThat(svg).contains("fill:#0d1117");
        assertThat(svg).doesNotContain("#ff5f56");   // a caption, never the dots of a window
        assertThat(svg.contains("stroke-opacity:0.3")).isEqualTo(terminal);
    }

    @Test
    void svgDataUri_decodesToSvg() {
        CuDump dump = CuDump.yaml(sample());
        String uri = dump.svgDataUri();
        assertThat(uri).startsWith("data:image/svg+xml;base64,");
        String decoded = new String(Base64.getDecoder().decode(uri.substring(uri.indexOf(',') + 1)), StandardCharsets.UTF_8);
        assertThat(decoded).isEqualTo(dump.svg());
    }

    @Test
    void save_choosesFormatByExtension(@TempDir Path dir) throws Exception {
        CuDump dump = CuDump.json(sample());
        assertThat(Files.readString(dump.save(dir.resolve("a/b/x.json")))).isEqualTo(dump.text() + "\n");
        assertThat(Files.readString(dump.save(dir.resolve("x.svg")))).isEqualTo(dump.svg());
        assertThat(Files.readString(dump.save(dir.resolve("x.html")))).contains("<title>x.html</title>", dump.html());
        assertThat(Files.readString(dump.save(dir.resolve("x.ansi")))).isEqualTo(dump.ansi() + "\n");
    }

    @Test
    void fontSize_mustBePositive() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuDump.json(1).fontSize(0));
        assertThat(CuDump.json(1).fontSize(20).svg()).contains("font-size=\"20\"");
    }

    @Test
    void dumpUtils_delegatesToDump() {
        Object value = sample();
        assertThat(DumpUtils.dumpAsJsonTxt(value)).isEqualTo(CuDump.json(value).text());
        assertThat(DumpUtils.dumpAsYamlTxt(value)).isEqualTo(CuDump.yaml(value).text());
        assertThat(DumpUtils.dumpAsJsonHtml(value)).isEqualTo(CuDump.json(value).html());
        assertThat(DumpUtils.dumpAsYamlSvg(value)).isEqualTo(CuDump.yaml(value).svg());
    }
}
