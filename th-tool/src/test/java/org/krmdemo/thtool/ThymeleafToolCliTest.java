package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * The commands of {@link ThymeleafTool} ({@code eval}, {@code process}, {@code process-dir}) and the ways to give
 * variables, run in this JVM against files in a temporary directory: nothing of the repository is needed.
 */
class ThymeleafToolCliTest {

    @TempDir
    Path tmp;

    Path varsDir;

    @BeforeEach
    void writeVars() throws IOException {
        varsDir = Files.createDirectories(tmp.resolve("vars"));
        write(varsDir.resolve("var-person.json"), "{\"name\":\"Ann\",\"age\":7}");
        write(varsDir.resolve("var-list.json"), "[\"x\",\"y\"]");
        write(varsDir.resolve("var-scalar.json"), "42");                   // neither an object nor an array: skipped
        write(varsDir.resolve("var-settings.properties"), "mode=fast");
        write(varsDir.resolve("var-nothing.properties"), "# no properties"); // empty: skipped
        write(varsDir.resolve("var-empty.json"), "{}");
        write(varsDir.resolve("readme.txt"), "not a variable");
    }

    // ------------------------------------------- eval --------------------------------------------

    @Test
    void evalWithVariablesOfTheDirectory() {
        assertThat(run("eval", "person.name + ' ' + list[1] + ' ' + settings.mode")).isZero();
        assertThat(out()).isEqualTo("Ann y fast\n");
    }

    @Test
    void evalOfNullEmptyBlankAndUnknown() {
        assertThat(run("eval", "person.nothing")).isZero();
        assertThat(out()).isEmpty();
        assertThat(err()).isEqualTo("(the value is null)\n");
        assertThat(run("eval", "''")).isZero();
        assertThat(err()).isEqualTo("(the value is an empty string)\n");
        assertThat(run("eval", "' '")).isZero();
        assertThat(out()).isEqualTo(" \n");
        assertThat(err()).isEqualTo("(the value is blank: 1 whitespace character)\n");
        assertThat(run("eval", "empty")).isZero();
        assertThat(out()).isEqualTo("{}\n");
        assertThat(err()).isEmpty();
        assertThat(run("eval", "persn")).as("a single unknown name is a typo").isEqualTo(1);
        assertThat(err()).startsWith("error: unknown variable 'persn' - did you mean 'person'?\n")
            .contains("hint: the variables: ");
        assertThat(run("eval", "scalar")).as("a scalar JSON file is not a variable").isEqualTo(1);
        assertThat(err()).startsWith("error: unknown variable 'scalar'");
        assertThat(run("eval", "null")).isZero();
        assertThat(err()).isEqualTo("(the value is null)\n");
    }

    @Test
    void evalFormats() throws IOException {
        assertThat(run("eval", "list")).isZero();
        assertThat(out()).as("a list: one item per line").isEqualTo("x\ny\n");
        assertThat(run("eval", "'a,b,c'.split(',')")).isZero();
        assertThat(out()).as("an array: one item per line").isEqualTo("a\nb\nc\n");
        assertThat(run("eval", "'<b>&</b>'")).isZero();
        assertThat(out()).as("not HTML: as it is").isEqualTo("<b>&</b>\n");
        assertThat(run("eval", "--format", "json", "person")).isZero();
        assertThat(out()).isEqualTo("{\n  \"name\": \"Ann\",\n  \"age\": 7\n}\n");
        assertThat(run("eval", "-f", "yaml", "person")).isZero();
        assertThat(out()).isEqualTo("name: Ann\nage: 7\n");
        assertThat(run("--color", "always", "eval", "-f", "yaml", "person")).isZero();
        assertThat(out()).as("colors on request").contains("\u001B[");
        Path svg = tmp.resolve("pics/person.svg");
        assertThat(run("eval", "-f", "yaml-svg", "-o", svg.toString(), "person")).isZero();
        assertThat(svg).content().startsWith("<svg").contains("th-tool eval person");
        Path html = tmp.resolve("person.html");
        assertThat(run("eval", "-f", "json-html", "-o", html.toString(), "person")).isZero();
        assertThat(html).content().contains("<html").contains("cu-dump-json");
        assertThat(out()).isEmpty();
        assertThat(run("eval", "--format", "jsn", "person")).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--format': 'jsn' is not a format (did you mean 'json'?)");
    }

    @Test
    void evalPicksJsonForMapsAndTextForTheRest() {
        assertThat(run("eval", "person")).isZero();
        assertThat(out()).as("a map: JSON without --format").isEqualTo("{\n  \"name\": \"Ann\",\n  \"age\": 7\n}\n");
        assertThat(run("eval", "-f", "text", "person")).isZero();
        assertThat(out()).as("text on request").isEqualTo("{name=Ann, age=7}\n");
        assertThat(run("eval", "{person, person}")).isZero();
        assertThat(out()).as("a list of maps: JSON").startsWith("[\n  {\n");
        assertThat(run("eval", "'1 + ' + 2")).isZero();
        assertThat(out()).isEqualTo("1 + 2\n");
        assertThat(run("eval", "--only", "$.name", "person")).isZero();
        assertThat(out()).as("--only means JSON").isEqualTo("{\n  \"name\": \"Ann\"\n}\n");
        assertThat(ThymeleafToolEval.auto(new java.lang.StringBuilder("x"))).isEqualTo(ThymeleafToolEval.Format.TEXT);
        assertThat(ThymeleafToolEval.auto(new Object())).as("no toString of its own").isEqualTo(ThymeleafToolEval.Format.JSON);
        assertThat(ThymeleafToolEval.auto(new Object[] {1, java.util.Map.of()})).isEqualTo(ThymeleafToolEval.Format.JSON);
        assertThat(ThymeleafToolEval.auto(new int[] {1, 2})).isEqualTo(ThymeleafToolEval.Format.TEXT);
        assertThat(ThymeleafToolEval.auto(java.time.LocalDate.of(2026, 12, 9))).isEqualTo(ThymeleafToolEval.Format.TEXT);
        assertThat(ThymeleafToolEval.auto(null)).isEqualTo(ThymeleafToolEval.Format.TEXT);
    }

    @Test
    void evalSplitPaths() {
        String sep = java.io.File.pathSeparator;
        Object split = ThymeleafToolEval.splitPaths(java.util.Map.of("outer", java.util.List.of(java.util.Map.of(
            "PATH", "/a" + sep + sep + "/b", "java.class.path", "x.jar", "HOME", "/home/ann", "MANPATH", 3))));
        assertThat(split).isEqualTo(java.util.Map.of("outer", java.util.List.of(java.util.Map.of(
            "PATH", java.util.List.of("/a", "/b"), "java.class.path", java.util.List.of("x.jar"),
            "HOME", "/home/ann", "MANPATH", 3))));
        assertThat(ThymeleafToolEval.splitPaths("a" + sep + "b")).as("only values in maps").isEqualTo("a" + sep + "b");
        assertThat(run("eval", "--only", "$['java.class.path']", "cu.sys")).isZero();
        assertThat(out()).as("split by default").startsWith("{\n  \"java.class.path\": [\n    \"");
        assertThat(run("eval", "--no-split-paths", "--only", "$['java.class.path']", "cu.sys")).isZero();
        assertThat(out()).as("as it is on request").startsWith("{\n  \"java.class.path\": \"");
        assertThat(run("eval", "cu.sys['java.class.path']")).isZero();
        assertThat(out()).as("one value: the string").doesNotStartWith("[");
    }

    @Test
    void evalJavaApi() {
        ThymeleafTool tt = new ThymeleafTool(ctx -> ctx.setVariable("n", 7));
        assertThat(tt.evaluate("n * 6")).isEqualTo(42);
        assertThat(tt.evaluate("{1, 2}")).isEqualTo(List.of(1, 2));
        assertThat(tt.variableNames()).as("nothing is left of the evaluation").containsExactlyInAnyOrder("n", "tth");
        assertThatThrownBy(() -> tt.evaluate("n +"))
            .isInstanceOf(ThToolException.class)
            .hasMessage("syntax error in 'n +'")
            .satisfies(ex -> assertThat(((ThToolException) ex).report()).startsWith("error: syntax error in 'n +'\n"));
        assertThatThrownBy(() -> tt.evaluate(" ")).isInstanceOf(ThToolException.class)
            .hasMessage("the expression is empty");
    }

    @Test
    void evalIntoFile() throws IOException {
        Path file = tmp.resolve("out/eval.txt");
        assertThat(run("eval", "--output", file.toString(), "1 + 2")).isZero();
        assertThat(Files.readString(file)).as("a file: no line break added").isEqualTo("3");
        assertThat(run("eval", "--output", file.toString(), "2 + 2")).as("over an existing file").isZero();
        assertThat(Files.readString(file)).isEqualTo("4");
        assertThat(out()).isEmpty();
    }

    @Test
    void pngOutput() throws IOException {
        Path png = tmp.resolve("out/formula.png");
        assertThat(run("eval", "--output", png.toString(), "cu.latex('x^2').svg()")).isZero();
        byte[] bytes = Files.readAllBytes(png);
        assertThat(new String(bytes, 1, 3, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("PNG");
        assertThat(javax.imageio.ImageIO.read(png.toFile()).getWidth()).isGreaterThan(20);

        Path template = write(tmp.resolve("box.svg.th"),
            "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:th=\"http://www.thymeleaf.org\" th:width=\"${3 * 10}\" height=\"20\"><rect width=\"5\" height=\"5\"/></svg>");
        Path card = tmp.resolve("out/box.png");
        assertThat(run("process", "--output", card.toString(), template.toString())).isZero();
        assertThat(javax.imageio.ImageIO.read(card.toFile()).getWidth()).as("2 pixels per unit").isEqualTo(60);
        assertThat(err()).contains("wrote " + card);

        assertThat(run("eval", "--output", tmp.resolve("n.png").toString(), "1 + 2")).isEqualTo(1);
        assertThat(err()).contains("error: --output " + tmp.resolve("n.png") + ": the result is not SVG")
            .contains("hint: a PNG is drawn from an SVG result");
        assertThat(tmp.resolve("n.png")).doesNotExist();
        Path text = write(tmp.resolve("t.svg.th"), "<svg width=\"5\" height=\"5\"><text>A</text></svg>");
        assertThat(run("process", "--output", tmp.resolve("t.png").toString(), text.toString())).isEqualTo(1);
        assertThat(err()).contains("cannot draw the SVG as PNG: the SVG element <text> is not supported");
    }

    @Test
    void transparentPngAndIcon() throws IOException {
        Path template = write(tmp.resolve("tile.svg.th"), "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"32\" "
            + "height=\"32\"><rect width=\"32\" height=\"32\" rx=\"8\" fill=\"#1f77b4\"/></svg>");
        Path white = tmp.resolve("white.png");
        Path clear = tmp.resolve("clear.png");
        Path before = tmp.resolve("before.png");
        assertThat(run("process", "--output", white.toString(), template.toString())).isZero();
        assertThat(run("process", "--png-background=transparent", "--output", clear.toString(), template.toString()))
            .isZero();
        assertThat(run("--png-background", "transparent", "process", "--output", before.toString(), template.toString()))
            .as("before the command too").isZero();
        assertThat(javax.imageio.ImageIO.read(white.toFile()).getRGB(0, 0)).as("the default: white").isEqualTo(0xFFFFFFFF);
        assertThat(javax.imageio.ImageIO.read(clear.toFile()).getRGB(0, 0) >>> 24).as("the corner: nothing").isZero();
        assertThat(Files.readAllBytes(before)).isEqualTo(Files.readAllBytes(clear));

        Path ico = tmp.resolve("icons/favicon.ico");
        assertThat(run("process", "--png-background=transparent", "--output", ico.toString(), template.toString()))
            .isZero();
        byte[] bytes = Files.readAllBytes(ico);
        assertThat(bytes).startsWith(0, 0, 1, 0, 3, 0);
        assertThat(new int[]{bytes[6], bytes[6 + 16], bytes[6 + 32]}).as("16, 32 and 48 pixels").containsExactly(16, 32, 48);
        assertThat(err()).contains("wrote " + ico);

        assertThat(run("eval", "--output", tmp.resolve("n.ico").toString(), "1 + 2")).isEqualTo(1);
        assertThat(err()).contains("the result is not SVG");
        assertThat(run("process", "--png-background=none", template.toString())).isEqualTo(2);
        assertThat(err()).contains("--png-background").contains("white, transparent");
    }

    @Test
    void evalWithVarFilesAndResources() throws IOException {
        Path json = write(tmp.resolve("some.json"), "{\"k\":\"from-file\"}");
        Path props = write(tmp.resolve("some.properties"), "p=from-props");
        assertThat(run("--var-file", "f=" + json, "--var-file", "g=" + props,
            "--var-res", "o=th-vars-test/object.json", "--var-res", "a=th-vars-test/array.json",
            "--var-res", "s=th-vars-test/scalar.json", "--var-res", "r=th-vars-test/props.properties",
            "--var-res", "e=th-vars-test/empty.properties",
            "eval", "f.k + ' ' + g.p + ' ' + o.name + ' ' + a[0] + ' ' + r.color + ' ' + (s == null) + ' ' + (e == null)"))
            .isZero();
        assertThat(out()).isEqualTo("from-file from-props from-resource r1 blue true true\n");
    }

    @Test
    void wrongVariables() {
        assertThat(run("--var-file", "no-equals-sign.json", "eval", "1")).isEqualTo(2);
        assertThat(err()).startsWith("error: --var-file no-equals-sign.json: the name of the variable is missing\n"
            + "  hint: write NAME=PATH, for example: --var-file person=data/person.json\n"
            + "  help:  th-tool eval --help\n");
        assertThat(run("eval", "--var-file", "x=" + tmp.resolve("missing.json"), "1")).as("after the command").isEqualTo(2);
        assertThat(err()).contains("no file '" + tmp.resolve("missing.json") + "'");
        assertThat(run("--var-file", "x=data.txt", "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("'data.txt' is not a .json, .yaml, .yml, .xml or .properties file");
        assertThat(run("--var-file", "x.y=data.json", "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("'x.y' is not a name of a variable");
        assertThat(run("--var-file", "x=" + varsDir.resolve("var-scalar.json"), "eval", "1")).isEqualTo(1);
        assertThat(err()).contains("the JSON is neither an object nor an array");
        assertThat(run("--var-res", "x=wrong.txt", "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("--var-res x=wrong.txt: 'wrong.txt' is not a .json, .yaml, .yml, .xml or .properties file");
        assertThat(run("--var-res", "x=no/such.json", "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("no resource 'no/such.json' on the class path");
        assertThat(runIn(tmp.resolve("readme-file-not-dir"), "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("no such directory");
        assertThat(runIn(tmp.resolve("vars/readme.txt"), "eval", "1")).isEqualTo(2);
        assertThat(err()).contains("not a directory");
        assertThat(run("--cu", "no.such.Clazz", "eval", "1")).isEqualTo(2);
        assertThat(err()).startsWith("error: --cu no.such.Clazz: ");
    }

    @Test
    void blankPropertiesAreNotVariables() throws IOException {
        write(varsDir.resolve("var-opts.properties"), "name=x\nempty=\nspaces=\\u0020\n");
        assertThat(run("eval", "opts.name + ' ' + opts.containsKey('empty') + ' ' + opts.containsKey('spaces')")).isZero();
        assertThat(out()).isEqualTo("x false false\n");
        write(varsDir.resolve("var-blank.properties"), "only=\n");
        assertThat(run("eval", "blank == null")).as("nothing left: no variable at all").isZero();
        assertThat(out()).isEqualTo("true\n");
    }

    @Test
    void varsDirWithoutVariables() throws IOException {
        Path none = Files.createDirectories(tmp.resolve("none"));
        write(none.resolve("other.json"), "{}");
        assertThat(runIn(none, "eval", "1 + 1")).isZero();
        assertThat(out()).isEqualTo("2\n");
    }

    // ------------------------------------------ process -------------------------------------------

    @Test
    void processToStandardOutputFileAndDirectory() throws IOException {
        Path template = write(tmp.resolve("t.txt"), "Hello, [(${person.name})]!");
        assertThat(run("process", template.toString())).isZero();
        assertThat(out()).isEqualTo("Hello, Ann!");

        Path target = tmp.resolve("out/t.txt");
        assertThat(run("process", "--output", target.toString(), template.toString())).isZero();
        assertThat(Files.readString(target)).isEqualTo("Hello, Ann!");
        assertThat(run("process", "--output", target.toString(), template.toString())).as("an existing file").isZero();
        assertThat(out()).isEmpty();

        Path dir = Files.createDirectories(tmp.resolve("out/dir"));
        assertThat(run("process", "--output", dir.toString(), template.toString())).as("into a directory").isZero();
        assertThat(out()).isEmpty();
        assertThat(dir.resolve("t.txt")).hasContent("Hello, Ann!");

        Path page = write(tmp.resolve("page.md.th"), "# [(${person.name})]");
        Path newDir = tmp.resolve("out/new");
        assertThat(run("process", "-o", newDir.toString(), template.toString(), page.toString()))
            .as("several templates: into a new directory, without .th").isZero();
        assertThat(newDir.resolve("t.txt")).hasContent("Hello, Ann!");
        assertThat(newDir.resolve("page.md")).hasContent("# Ann");

        assertThat(run("process", "-o", target.toString(), template.toString(), page.toString())).isEqualTo(2);
        assertThat(err()).contains("is a file, but there are 2 templates");
    }

    @Test
    void processAndEvalToTheClipboard() throws IOException {
        List<String> copied = new ArrayList<>();
        ThToolClipboard.Runner realRunner = ThToolClipboard.runner;
        var realBackend = ThToolClipboard.backendOfThisSystem;
        ThToolClipboard.backendOfThisSystem = () -> new ThToolClipboard.Linux("xclip");
        ThToolClipboard.runner = (command, env, input, dir) ->
            copied.add(command.get(command.size() - 1) + ": " + Files.readString(input).replace("\r\n", "\n"));
        try {
            Path page = write(tmp.resolve("page.html.th"), "<p>[(${person.name})]</p>");
            assertThat(run("process", "--clip", page.toString())).isZero();
            assertThat(out()).as("nothing to the standard output").isEmpty();
            assertThat(err()).contains("copied to the clipboard as HTML (--clip-as=text for its source) (10 bytes)");
            assertThat(run("process", "--clip-as=text", page.toString())).isZero();
            assertThat(run("eval", "--clip", "person.name")).isZero();
            assertThat(run("eval", "--clip", "--format", "json", "person")).isZero();
            assertThat(copied).hasSize(4).startsWith("text/html: <p>Ann</p>", "UTF8_STRING: <p>Ann</p>", "UTF8_STRING: Ann");
            assertThat(copied.get(3)).as("JSON, without colors").startsWith("UTF8_STRING: {").contains("Ann")
                .doesNotContain("\u001b");

            Path other = write(tmp.resolve("t.txt"), "x");
            assertThat(run("process", "--clip", page.toString(), other.toString())).isEqualTo(2);
            assertThat(err()).contains("--clip takes one template, not 2");
            assertThat(run("process", "--clip", "-o", tmp.resolve("o.html").toString(), page.toString())).isEqualTo(2);
            assertThat(err()).contains("--clip and --output cannot be used together");
            assertThat(run("eval", "--clip-as=jpg", "1")).isEqualTo(2);
            assertThat(err()).contains("'jpg' is not a kind of clipboard content");
            assertThat(run("eval", "--clip-as=png", "1")).isEqualTo(1);
            assertThat(err()).contains("error: --clip-as=png: the result is not SVG");

            ThToolClipboard.backendOfThisSystem = () -> ThToolClipboard.backend("Linux", Map.of(), c -> false);
            assertThat(run("eval", "--clip", "1 + 2")).isEqualTo(1);
            assertThat(err()).contains("error: no clipboard here").contains("hint: write the result into a file");
        } finally {
            ThToolClipboard.runner = realRunner;
            ThToolClipboard.backendOfThisSystem = realBackend;
        }
    }

    @Test
    void processMissingTemplate() {
        assertThat(run("process", tmp.resolve("missing.txt").toString())).isEqualTo(1);
        assertThat(err()).startsWith("error: no template '" + tmp.resolve("missing.txt") + "'\n")
            .contains("hint: a relative path starts at the current directory");
        assertThat(run("process", tmp.toString())).isEqualTo(1);
        assertThat(err()).contains("is a directory, not a template (for a directory: th-tool process-dir)");
    }

    // ---------------------------------------- process-dir -----------------------------------------

    @Test
    void globOfADirectory() {
        // a glob reads \\ as an escape: the directories of Windows are given with /, and the glob characters escaped
        assertThat(ThymeleafToolProcDir.globOf("C:\\Users\\ann\\site")).isEqualTo("C:/Users/ann/site");
        assertThat(ThymeleafToolProcDir.globOf("/tmp/a[1]/b{2}/c*?")).isEqualTo("/tmp/a\\[1\\]/b\\{2\\}/c\\*\\?");
    }

    @Test
    void theDefaultVarsDirIsOptionalOnEverySystem() {
        // the default as Picocli makes it (site\\th-vars on Windows) is read only when it is there
        File byDefault = new File(ThymeleafToolCtx.DEFAULT_VARS_DIR);
        assertThat(ThymeleafTool.shouldReadVarsDir(byDefault)).isEqualTo(byDefault.isDirectory());
        assertThat(ThymeleafTool.shouldReadVarsDir(new File("no-such-dir"))).as("given explicitly: an error later").isTrue();
    }

    @Test
    void processDirWithPatterns() throws IOException {
        Path in = inputSite();
        Path outDir = tmp.resolve("site-out");
        write(outDir.resolve("stale.txt"), "removed by --clean-output");

        assertThat(run("process-dir", "--input-dir", in.toString(), "--output-dir", outDir.toString(), "--clean-output",
            ".html", "/sub/*.md", "regex:.*\\.txt", "glob:**/*.xml", "!skip.html", ":-:raw.txt")).isZero();

        assertThat(outDir.resolve("stale.txt")).doesNotExist();
        assertThat(outDir.resolve("index.html")).content().isEqualTo("<p>Ann</p>");
        assertThat(outDir.resolve("sub/page.md")).content().isEqualTo("# Ann");
        assertThat(outDir.resolve("notes.txt")).content().isEqualTo("Ann fast");
        assertThat(outDir.resolve("data.xml")).content().isEqualTo("<a>Ann</a>");
        assertThat(outDir.resolve("skip.html")).as("skipped: copied as it is").content().isEqualTo("<p>[(${person.name})]</p>");
        assertThat(outDir.resolve("raw.txt")).as("skipped: copied as it is").content().isEqualTo("[(${person.name})]");
        assertThat(outDir.resolve("image.bin")).as("matches no pattern: copied").content().isEqualTo("[(${x})]");
        assertThat(outDir.resolve("helper.html")).content()
            .contains("dir=true").contains("file=true").contains("thread=");
        assertThat(out()).isEqualTo("rendered 6 and copied 3 files: " + in + " -> " + outDir + "\n");
    }

    @Test
    void processDirEverythingWithoutCleaning() throws IOException {
        Path in = inputSite();
        Path outDir = tmp.resolve("site-out");
        write(outDir.resolve("kept.txt"), "kept");
        assertThat(run("process-dir", "--input-dir", in.toString(), "--output-dir", outDir.toString())).isZero();
        assertThat(outDir.resolve("kept.txt")).exists();
        assertThat(outDir.resolve("image.bin")).as("every file is a template").content().isEqualTo("");
        assertThat(out()).isEqualTo("rendered 9 and copied 0 files: " + in + " -> " + outDir + "\n");
    }

    @Test
    void processDirDryRunAndCleaningNothing() throws IOException {
        Path in = inputSite();
        assertThat(run("process-dir", "--input-dir", in.toString())).isZero();
        assertThat(out()).startsWith("dry run (no --output-dir): 9 files would be rendered and 0 copied as they are\n")
            .contains("  render index.html\n").contains("  render sub" + File.separator + "page.md\n");

        Path empty = Files.createDirectories(tmp.resolve("empty-in"));
        Path outDir = tmp.resolve("empty-out");
        write(outDir.resolve("kept.txt"), "kept");
        assertThat(run("process-dir", "--input-dir", empty.toString(), "--output-dir", outDir.toString(), "--clean-output"))
            .isZero();
        assertThat(outDir.resolve("kept.txt")).as("no file to copy: nothing is cleaned").exists();

        Path newOut = tmp.resolve("new-out");
        assertThat(run("process-dir", "--input-dir", in.toString(), "--output-dir", newOut.toString(), "--clean-output"))
            .as("an output directory that does not exist yet: nothing to clean").isZero();
        assertThat(newOut.resolve("index.html")).exists();
    }

    // ------------------------------------------ process-dir --threads ---------------------------------

    // the same bytes with --threads 1 and in parallel, for every demo directory: ProcessDirGoldenTest

    @Test
    void processDirInParallelReportsEveryErrorInOrder() throws IOException {
        Path in = tmp.resolve("many-in");
        for (int i = 0; i < 24; i++) {
            write(in.resolve(String.format("p%02d.txt", i)), i % 7 == 3
                ? "line one\n[(${person.nmae})] and [(${1 +})]" : "[(${person.name})] " + i);
        }
        assertThat(run("process-dir", "--threads", "1", "-i", in.toString(), "-o", tmp.resolve("o1").toString()))
            .isEqualTo(1);
        String sequential = err();
        assertThat(sequential).contains("3 of 24 templates failed");
        assertThat(sequential.indexOf("p03.txt")).as("in the order of the files")
            .isLessThan(sequential.indexOf("p10.txt")).isPositive();
        assertThat(sequential.indexOf("p10.txt")).isLessThan(sequential.indexOf("p17.txt"));
        for (String threads : List.of("8", "24", "64")) {
            assertThat(run("process-dir", "--threads", threads, "-i", in.toString(), "-o", tmp.resolve("o" + threads).toString()))
                .isEqualTo(1);
            assertThat(err()).as("--threads %s", threads).isEqualTo(sequential);
            assertThat(tmp.resolve("o" + threads + "/p05.txt")).content().isEqualTo("Ann 5");
        }
    }

    @Test
    void processDirThreadsMustBePositive() throws IOException {
        Path in = inputSite();
        assertThat(run("process-dir", "--threads", "0", "-i", in.toString(), "-o", tmp.resolve("o").toString()))
            .isEqualTo(2);
        assertThat(err()).contains("--threads 0: at least 1").contains("--threads 1 renders one file after another");
        assertThat(run("process-dir", "--threads", "x", "-i", in.toString())).isEqualTo(2);
        assertThat(err()).contains("--threads");
    }

    @Test
    void processDirErrors() throws IOException {
        Path in = inputSite();
        assertThat(run("process-dir", "--input-dir", in.resolve("index.html").toString())).isEqualTo(2);
        assertThat(err()).contains("--input-dir " + in.resolve("index.html") + ": not a directory");
        assertThat(run("process-dir", "--input-dir", in.toString(), " foo:bar")).isEqualTo(2);
        assertThat(err()).contains("the PATTERN 'foo:bar' starts with 'foo:', but only 'glob:' and 'regex:' are known");
        assertThat(run("process-dir", "--input-dir", in.toString(), " ")).isEqualTo(2);
        assertThat(err()).contains("error: a PATTERN is blank");
        assertThat(run("process-dir")).isEqualTo(2);
        assertThat(err()).startsWith("error: missing required option: '--input-dir=DIR'\n");
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)  // POSIX permissions
    void processDirUnreadableInput() throws IOException {
        Path locked = Files.createDirectories(tmp.resolve("locked"));
        Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));
        try {
            assumeFalse(Files.isReadable(locked), "running as root");
            assertThat(run("process-dir", "--input-dir", locked.toString(), "--output-dir", tmp.resolve("o").toString()))
                .as("logged, nothing done").isZero();
            assertThat(out()).startsWith("rendered 0 and copied 0 files");
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    // ------------------------------------------- the rest -------------------------------------------

    @Test
    void varsDirIsOptionalOnlyByDefault() {
        assertThat(ThymeleafTool.shouldReadVarsDir(null)).isFalse();
        assertThat(ThymeleafTool.shouldReadVarsDir(varsDir.toFile())).isTrue();
        assertThat(ThymeleafTool.shouldReadVarsDir(new File("no-such-dir/th-vars"))).isTrue();   // explicit: reported
        File defaultDir = new File(ThymeleafToolCtx.DEFAULT_VARS_DIR);
        assertThat(ThymeleafTool.shouldReadVarsDir(defaultDir)).isEqualTo(defaultDir.isDirectory());
    }

    @Test
    void mainExitsWithTheCode() {
        IntConsumer original = ThymeleafTool.exit;
        List<Integer> codes = new ArrayList<>();
        ThymeleafTool.exit = codes::add;
        try {
            ThymeleafTool.main("--vars-dir", varsDir.toString(), "eval", "1");
            ThymeleafTool.main("no-such-command");
        } finally {
            ThymeleafTool.exit = original;
        }
        assertThat(codes).hasSize(2).first().isEqualTo(0);
        assertThat(codes.get(1)).isNotZero();
    }

    @Test
    void apiWithoutCommandLine() throws Exception {
        ThymeleafTool tt = new ThymeleafTool();
        tt.initVars();  // no options at all: no variables
        assertThat(tt.processTemplateContent(" ")).isNull();
        assertThat(tt.processTemplateContent("[[${1 + 1}]]")).isEqualTo("2");
        assertThat(tt.varsCtx.getThToolHelper().toString()).contains("\"threadName\"");

        tt.varsCtx.setVariable("text", "abc");
        assertThat(tt.varsCtx.typedVar("text", CharSequence.class)).isEqualTo("abc");
        assertThat(tt.varsCtx.typedVar("missing", String.class, "default")).isEqualTo("default");
        assertThatIllegalStateException().isThrownBy(() -> tt.varsCtx.typedVar("text", Map.class))
            .withMessageContaining("Context variable 'text' of type 'class java.lang.String' is not an instance of");
    }

    // ------------------------------------------------------------------------------------------------

    private Path inputSite() throws IOException {
        Path in = tmp.resolve("site-in");
        write(in.resolve("index.html"), "<p>[(${person.name})]</p>");
        write(in.resolve("skip.html"), "<p>[(${person.name})]</p>");
        write(in.resolve("helper.html"),
            "dir=[(${tth.inputDir != null})] file=[(${tth.inputFileAvailable})] thread=[(${tth.threadName})]");
        write(in.resolve("sub/page.md"), "# [(${person.name})]");
        write(in.resolve("notes.txt"), "[(${person.name})] [(${settings.mode})]");
        write(in.resolve("raw.txt"), "[(${person.name})]");
        write(in.resolve("data.xml"), "<a>[(${person.name})]</a>");
        write(in.resolve("image.bin"), "[(${x})]");
        write(in.resolve("sub/other.md"), "[(${list[0]})]");  // not under /sub/*.md? it is: processed
        return in;
    }

    // ------------------------------------- YAML, XML, stdin --------------------------------------

    @Test
    void yamlAndXmlFiles() throws IOException {
        Path yaml = write(tmp.resolve("conf.yaml"), "name: demo\nport: 8080\ntags: [a, b]\n");
        Path yml = write(tmp.resolve("list.yml"), "- x\n- y\n");
        Path xml = write(tmp.resolve("pom.xml"),
            "<project><name>demo</name><dep id=\"a\"/><dep id=\"b\"/><v unit=\"s\">5</v></project>");
        assertThat(run("--var-file", "c=" + yaml, "--var-file", "l=" + yml, "--var-file", "p=" + xml, "eval",
            "c.name + ' ' + c.tags[1] + ' ' + l[0] + ' ' + p.dep[1].id + ' ' + p.v.unit + p.v['']"))
            .as(err()).isZero();
        assertThat(out()).isEqualTo("demo b x b s5\n");
        assertThat(run("--var-file", "c=" + yaml, "eval", "c.port + 1")).isZero();
        assertThat(out()).as("YAML numbers stay numbers").isEqualTo("8081\n");
        assertThat(run("eval", "files.yaml('" + yaml.toString().replace("\\", "/") + "').port")).isZero();
        assertThat(out()).isEqualTo("8080\n");
        assertThat(run("eval", "files.xml('" + xml.toString().replace("\\", "/") + "').name")).isZero();
        assertThat(out()).isEqualTo("demo\n");
    }

    @Test
    void varsDirReadsYamlAndXml() throws IOException {
        write(varsDir.resolve("var-conf.yaml"), "mode: slow\n");
        write(varsDir.resolve("var-pom.xml"), "<project><name>demo</name></project>");
        write(varsDir.resolve("var-one.yml"), "1\n");                        // a single value: skipped
        assertThat(run("eval", "conf.mode + ' ' + pom.name + ' ' + person.name")).as(err()).isZero();
        assertThat(out()).isEqualTo("slow demo Ann\n");
        assertThat(run("eval", "one")).isEqualTo(1);
        assertThat(err()).startsWith("error: unknown variable 'one'");
    }

    @Test
    void standardInput() {
        assertThat(runWithInput("{\"a\": [1, 2]}", "--var-file", "d=-", "eval", "d.a[1] * 10")).isZero();
        assertThat(out()).as("JSON").isEqualTo("20\n");
        assertThat(runWithInput("name: Ann\ntags: [x, y]\n", "--var-file", "d=-", "eval", "d.tags[1]")).isZero();
        assertThat(out()).as("YAML").isEqualTo("y\n");
        assertThat(runWithInput("  <r><k>v</k></r>", "--var-file", "d=-", "eval", "d.k")).isZero();
        assertThat(out()).as("XML").isEqualTo("v\n");
        assertThat(runWithInput("{}", "--var-file", "a=-", "--var-file", "b=-", "eval", "1")).isEqualTo(2);
        assertThat(err()).startsWith("error: --var-file b=-: the standard input is read only once\n");
    }

    @Test
    void wrongData() throws IOException {
        Path yaml = write(tmp.resolve("bad.yaml"), "a: [1,\n");
        assertThat(run("--var-file", "b=" + yaml, "eval", "b")).isEqualTo(1);
        assertThat(err()).startsWith("error: --var-file b=" + yaml + ": not YAML: while parsing a flow node; expected"
            + " the node content, but found '<stream end>' (line 2, column 1)\n  hint: check the file with a YAML validator");
        Path xml = write(tmp.resolve("bad.xml"), "<a><b></a>");
        assertThat(run("--var-file", "b=" + xml, "eval", "b")).isEqualTo(1);
        assertThat(err()).startsWith("error: --var-file b=" + xml + ": not XML: Unexpected close tag </a>; expected </b>."
            + " (line 1, column 10)\n  hint: check the file with an XML validator");
        Path scalar = write(tmp.resolve("one.yaml"), "7");
        assertThat(run("--var-file", "s=" + scalar, "eval", "s")).isEqualTo(1);
        assertThat(err()).contains("the YAML is neither an object nor an array");
        assertThat(runWithInput("[1,", "--var-file", "d=-", "eval", "d")).isEqualTo(1);
        assertThat(err()).startsWith("error: --var-file d=-: not YAML: ");
    }

    // ------------------------------------------- diff ---------------------------------------------

    @Test
    void diffOfTwoFiles() throws IOException {
        Path before = write(tmp.resolve("before.yaml"), "name: demo\nversion: 1.0\nusers:\n"
            + "  - {id: 1, name: Ann}\n  - {id: 2, name: Bob}\ntags: [a, b]\nupdatedAt: 2026-01-01\n");
        Path after = write(tmp.resolve("after.json"), "{\"version\": 1, \"name\": \"demo\", \"tags\": [\"b\", \"a\"],"
            + " \"users\": [{\"id\": 1, \"name\": \"Anna\"}], \"updatedAt\": \"2026-12-07\"}");
        String[] options = {"--match-by", "$.users=id", "--unordered", "$.tags", "--ignore", "$.updatedAt"};
        assertThat(run(concat(new String[]{"diff", before.toString(), after.toString()}, options))).as(err()).isZero();
        assertThat(out()).isEqualTo("""
              name: demo
              version: 1.0
              users:
              - id: 1
            -   name: Ann
            +   name: Anna
            - - id: 2
            -   name: Bob
              tags:
              - a
              - b
            """);
        assertThat(err()).as("no summary when the output is not a terminal").isEmpty();
        assertThat(run(concat(new String[]{"reconcile", "-f", "changes", "--exit-code", before.toString(),
            after.toString()}, options))).isEqualTo(ThymeleafToolDiff.EXIT_DIFFERENT);
        assertThat(out()).isEqualTo("""
            ~ $.users[?(@.id == 1)].name: "Ann" -> "Anna"
            - $.users[?(@.id == 2)]: {"id":2,"name":"Bob"}
            """);
        assertThat(run("diff", "--exit-code", "-f", "changes", before.toString(), before.toString())).isZero();
        assertThat(out()).isEmpty();
        assertThat(runWithInput("{\"name\": \"demo\"}", "diff", "-f", "changes-json", "-", after.toString(),
            "--ignore", "$.users", "--ignore", "$.tags", "--ignore", "$.updatedAt")).isZero();
        assertThat(out()).isEqualTo("[\n  {\n    \"kind\": \"added\",\n    \"path\": \"$.version\",\n    \"after\": 1\n  }\n]\n");
        Path html = tmp.resolve("out/diff.html");
        assertThat(run("diff", "-f", "yaml-html", "-o", html.toString(), before.toString(), after.toString())).isZero();
        assertThat(Files.readString(html)).contains("<title>th-tool diff ", "cu-reconcile-removed", "cu-reconcile-added");
        assertThat(err()).startsWith("wrote " + html + ": (0 added, 1 removed, 4 changed)");
    }

    @Test
    void diffErrors() throws IOException {
        Path a = write(tmp.resolve("a.json"), "{}");
        assertThat(run("diff", "-f", "yalm", a.toString(), a.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--format': 'yalm' is not a format of diff"
            + " (did you mean 'yaml'?)");
        assertThat(run("diff", "--match-by", "$.users", a.toString(), a.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: --match-by $.users: no key after '='\n");
        assertThat(run("diff", "--ignore", "$..[", a.toString(), a.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: not a JsonPath: $..[");
        assertThat(run("diff", a.toString(), "nope.txt")).isEqualTo(2);
        assertThat(err()).startsWith("error: diff AFTER: 'nope.txt' is not a .json, .yaml, .yml, .xml or .properties file\n");
        assertThat(run("diff", a.toString(), tmp.resolve("nope.json").toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: diff AFTER: no file '");
        assertThat(run("diff", "-", "-")).isEqualTo(2);
        assertThat(err()).startsWith("error: diff - -: the standard input is read only once\n");
        assertThat(run("diff", a.toString())).isEqualTo(2);
        assertThat(err()).contains("AFTER");
        assertThat(run("eval", "cu.reconcile(#{'a': 1}, #{'a': 2}).changes")).isZero();
        assertThat(out()).isEqualTo("~ $.a: 1 -> 2\n");
    }

    // ------------------------------------------- ansi ---------------------------------------------

    static final String RED_FRAGMENT = "This is a \u001B[31mred fragment\u001B[39m of text\r\n";

    @Test
    void ansiFormats() throws IOException {
        Path in = write(tmp.resolve("out.txt"), RED_FRAGMENT);
        assertThat(run("ansi", in.toString())).as(err()).isZero();
        assertThat(out()).isEqualTo("This is a red fragment of text\n");
        assertThat(runWithInput(RED_FRAGMENT, "ansi", "-f", "html")).isZero();
        assertThat(out()).contains("<title>th-tool ansi</title>", "<span style=\"color:#cd3131\">red fragment</span>");
        assertThat(runWithInput(RED_FRAGMENT, "ansi", "-", "--format", "SVG", "--theme", "dark", "--font-size", "12",
            "--title", "$ ./demo.sh")).isZero();
        assertThat(out()).startsWith("<svg ").contains("aria-label=\"$ ./demo.sh\"", "font-size=\"12\"", "#0d1117");
        Path svg = tmp.resolve("pics/out.svg");
        assertThat(run("ansi", "-o", svg.toString(), in.toString())).isZero();
        assertThat(Files.readString(svg)).startsWith("<svg ").contains("<desc>This is a red fragment of text</desc>");
        assertThat(err()).isEqualTo("wrote " + svg + "\n");
        Path html = tmp.resolve("out.html");
        assertThat(run("ansi", "-o", html.toString(), in.toString())).isZero();
        assertThat(Files.readString(html)).startsWith("<!DOCTYPE html>").contains("<title>out.html</title>");
        Path text = tmp.resolve("plain.txt");
        assertThat(run("ansi", "-f", "text", "-o", text.toString(), in.toString())).isZero();
        assertThat(Files.readString(text)).isEqualTo("This is a red fragment of text\n");
        assertThat(run("eval", "cu.ansiStrip('a\u001B[1mb')")).isZero();
        assertThat(out()).isEqualTo("ab\n");
    }

    @Test
    void ansiErrors() throws IOException {
        Path in = write(tmp.resolve("out.txt"), RED_FRAGMENT);
        assertThat(run("ansi", "-f", "svgg", in.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--format': 'svgg' is not a format of ansi"
            + " (did you mean 'svg'?); they are: text, html, svg");
        assertThat(run("ansi", "--theme", "drak", in.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--theme': 'drak' is not a theme of ansi"
            + " (did you mean 'dark'?)");
        assertThat(run("ansi", "--font-size", "0", in.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: ansi --font-size 0: the size must be positive\n");
        assertThat(run("ansi", tmp.resolve("nope.txt").toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: ansi: no file '");
        assertThat(run("ansi", in.toString(), in.toString())).isEqualTo(2);
    }

    // ------------------------------------------- record -------------------------------------------

    static final String PASS_FAIL = "\u001B[32mPASS\u001B[0m 12\n\u001B[31mFAIL\u001B[0m 1\n";

    @Test
    void record_teesRecordsAndRenders() throws IOException {
        Path dir = tmp.resolve("records");
        Path png = dir.resolve("t.png");
        Path html = dir.resolve("t.html");
        Path txt = dir.resolve("t.txt");
        Path play = dir.resolve("t-play.svg");
        assertThat(runWithInput(PASS_FAIL, "record", "--dir", dir.toString(), "--name", "t", "--skin", "macos",
            "--title", "$ ./test.sh", "--play", "-o", png.toString(), "-o", html.toString(), "-o", txt.toString(),
            "-o", play.toString())).as(err()).isZero();
        assertThat(out()).isEqualTo(PASS_FAIL);   // passed on unchanged
        Path cast = dir.resolve("t.cast");
        assertThat(err()).startsWith("wrote " + cast + ": recorded 2 lines in ")
            .endsWith("\nwrote " + png + "\nwrote " + html + "\nwrote " + txt + "\nwrote " + play + "\n");
        assertThat(Files.readString(cast)).contains("\"title\":\"$ ./test.sh\"", "\"TH_TOOL_SKIN\":\"macos\"",
            "\"TH_TOOL_THEME\":\"light\"", "\"o\", \"\\u001B[32mPASS");
        assertThat(Files.readString(txt)).isEqualTo("PASS 12\nFAIL 1\n");
        assertThat(Files.readAllBytes(png)).startsWith(0x89, 'P', 'N', 'G');
        assertThat(Files.readString(html)).contains("<title>t.html</title>", "class=\"cu-play\"", "data-skin=\"macos\"");
        assertThat(Files.readString(play)).contains("data-steps=\"", "@keyframes");

        // the default: the recording and its last screen as a still SVG, next to each other
        Path other = tmp.resolve("other");
        assertThat(runWithInput("plain\n", "record", "--dir", other.toString(), "--name", "d", "--no-tee", "--skin", "plain"))
            .as(err()).isZero();
        assertThat(out()).isEmpty();
        assertThat(err()).endsWith("\nwrote " + other.resolve("d.svg") + "\n");
        assertThat(Files.readString(other.resolve("d.svg"))).contains("data-skin=\"plain\"").doesNotContain("@keyframes");
        assertThat(other.resolve("d.cast")).isNotEmptyFile();

        // th-tool ansi renders a recording again, in its own window and theme, or in another skin
        Path again = tmp.resolve("again.svg");
        assertThat(run("ansi", cast.toString(), "-o", again.toString())).as(err()).isZero();
        assertThat(Files.readString(again)).contains("data-skin=\"macos\"", "aria-label=\"$ ./test.sh\"");
        assertThat(run("ansi", cast.toString(), "--skin", "plain", "--theme", "dark", "-o", again.toString())).isZero();
        assertThat(Files.readString(again)).contains("data-skin=\"plain\"", "#0d1117");
    }

    @Test
    void record_marksSpeedEmailAnsiGif() throws IOException {
        Path dir = tmp.resolve("rec");
        Path ansiFile = dir.resolve("m.ansi");
        Path html = dir.resolve("m.html");
        assertThat(runWithInput("> Task :a\nok\n\u001B[32m> Task :b\u001B[0m\ndone\n", "record", "--dir", dir.toString(),
            "--name", "m", "--skin", "plain", "--mark", "^> Task :", "--speed", "2", "--idle-limit", "1.5",
            "--rows", "12", "--email", "-o", ansiFile.toString(), "-o", html.toString())).as(err()).isZero();
        Path cast = dir.resolve("m.cast");
        // two markers, the header keeps the idle limit and the rows
        assertThat(err()).startsWith("wrote " + cast + ": recorded 4 lines in ").contains(", 2 markers\n")
            .contains("wrote " + dir.resolve("m-email.html") + "\n", "wrote " + dir.resolve("m.gif") + "\n");
        String recording = Files.readString(cast);
        assertThat(recording).contains("\"height\":12", "\"idle_time_limit\":1.5", "\"m\", \"> Task :a\"",
            "\"m\", \"> Task :b\"");
        // the last screen with its colors; the page for a mail has inline styles and no script
        assertThat(Files.readString(ansiFile)).isEqualTo("> Task :a\nok\n\u001B[0;32m> Task :b\u001B[0m\ndone\n");
        assertThat(Files.readString(dir.resolve("m-email.html"))).contains("style=\"").doesNotContain("<script", "<svg");
        assertThat(Files.readAllBytes(dir.resolve("m.gif"))).startsWith('G', 'I', 'F', '8', '9', 'a');
        // a page with one step only plays nothing: the chapters belong to a played recording
        assertThat(Files.readString(html)).contains("<title>m.html</title>");
    }

    @Test
    void replay_playsWithTheTimingFasterShortenedOrLineByLine() throws IOException {
        Path cast = tmp.resolve("r.cast");
        Files.writeString(cast, String.join("\n",
            "{\"version\": 2, \"width\": 40, \"height\": 5, \"idle_time_limit\": 3}",
            "[0.5, \"o\", \"\\u001b[32mone\\u001b[0m\\r\\n\"]",
            "[1.5, \"o\", \"50%\\r\"]",
            "[9.5, \"o\", \"100%\\r\\n\"]",
            "[9.6, \"m\", \"done\"]", ""));
        List<Double> waits = new java.util.ArrayList<>();
        ThymeleafToolReplay.Sleeper real = ThymeleafToolReplay.sleeper;
        ThymeleafToolReplay.sleeper = waits::add;
        try {
            // to a pipe: no escape sequences; the pauses as recorded, the long one shortened to the limit
            assertThat(run("replay", cast.toString())).as(err()).isZero();
            assertThat(out()).isEqualTo("one\n50%\r100%\n");   // out() reads \r\n as \n
            assertThat(waits).containsExactly(0.5, 1.0, 3.0);
            waits.clear();
            assertThat(run("--color", "always", "replay", cast.toString(), "--speed", "2", "--idle-limit", "1")).isZero();
            assertThat(out()).startsWith("\u001b[32mone\u001b[0m\n");
            assertThat(waits).containsExactly(0.25, 0.5, 0.5);
            waits.clear();
            assertThat(run("replay", cast.toString(), "--typed", "0.2")).isZero();
            assertThat(waits).containsExactly(0.2);   // two lines: one pause between them
            waits.clear();
            // the last screen at once: the progress line redrawn, colors on request
            assertThat(run("replay", cast.toString(), "--last")).isZero();
            assertThat(out()).isEqualTo("one\n100%\n");
            assertThat(run("--color", "always", "replay", cast.toString(), "--last")).isZero();
            assertThat(out()).startsWith("\u001B[0;32mone\u001B[0m\n");
            assertThat(waits).isEmpty();
        } finally {
            ThymeleafToolReplay.sleeper = real;
        }
        // errors: a clear message, exit code 2 for the command line, 1 for a file that is not a recording
        assertThat(run("replay", tmp.resolve("nope.cast").toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: replay: no file '" + tmp.resolve("nope.cast") + "'\n");
        Path text = Files.writeString(tmp.resolve("t.txt"), "just text\n");
        assertThat(run("replay", text.toString())).isEqualTo(1);
        assertThat(err()).startsWith("error: replay: " + text + " is not a recording\n");
        assertThat(run("replay", cast.toString(), "--speed", "0")).isEqualTo(2);
        assertThat(err()).startsWith("error: replay --speed 0.0: from 0.1 to 100\n");
        assertThat(run("replay", cast.toString(), "--last", "--typed", "1")).isEqualTo(2);
        assertThat(run("replay")).isEqualTo(2);
    }

    @Test
    void banner_bigLettersColoredOnRequest() throws IOException {
        // to a pipe: plain text, the same as cu.banner
        assertThat(run("banner", "th-tool")).as(err()).isZero();
        assertThat(out()).isEqualTo(org.krmdemo.core.text.CuBanner.banner("th-tool").text() + "\n");
        assertThat(run("banner", "--font", "small", "Hi", "there")).isZero();
        assertThat(out()).isEqualTo(org.krmdemo.core.text.CuBanner.banner("Hi there", "small").text() + "\n");
        assertThat(run("banner", "-f", "slant", "a\\nb")).isZero();
        assertThat(out()).isEqualTo(org.krmdemo.core.text.CuBanner.banner("a\nb", "slant").text() + "\n");
        // colors: only when asked for (or on a terminal)
        assertThat(run("banner", "--gradient", "#2b6cb0,#38b2ac", "Hi")).isZero();
        assertThat(out()).doesNotContain("\u001B[");
        assertThat(run("--color", "always", "banner", "--gradient", "red", "Hi")).isZero();
        assertThat(out()).contains("\u001B[38;").contains("\u001B[0m");
        // a narrow width wraps the words
        assertThat(run("banner", "--font", "small", "--width", "20", "core", "utils")).isZero();
        assertThat(out().lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(20));
        // into files: a picture with the colors, plain text
        Path svg = tmp.resolve("pics/th-tool.svg");
        assertThat(run("banner", "-g", "rainbow", "--theme", "dark", "-o", svg.toString(), "th-tool")).as(err()).isZero();
        assertThat(Files.readString(svg)).startsWith("<svg").contains("#e6261f");
        Path txt = tmp.resolve("banner.txt");
        assertThat(run("banner", "-g", "rainbow", "-o", txt.toString(), "ok")).isZero();
        assertThat(Files.readString(txt)).isEqualTo(org.krmdemo.core.text.CuBanner.banner("ok").text() + "\n");
        // a ready style, and --font or --gradient change one part of it
        assertThat(run("--color", "always", "banner", "--style", "wordmark", "Hi")).isZero();
        assertThat(out()).isEqualTo(org.krmdemo.core.text.CuBanner.banner("Hi").style("wordmark")
            .ansi(org.krmdemo.core.text.CuBanner.Depth.of(System.getenv())) + "\n");
        assertThat(run("banner", "-s", "neon", "--font", "small", "Hi")).isZero();
        assertThat(out()).isEqualTo(org.krmdemo.core.text.CuBanner.banner("Hi", "small").text() + "\n");
        assertThat(run("banner", "--style", "noen", "x")).isEqualTo(2);
        assertThat(err()).contains("no such style", "did you mean 'neon'", "classic, wordmark, neon, compact");
        // errors: what is wrong, and what is right
        assertThat(run("banner", "--font", "slnat", "x")).isEqualTo(2);
        assertThat(err()).startsWith("error: banner --font 'slnat': no such font (did you mean 'slant'?)\n");
        assertThat(run("banner", "--gradient", "bleu", "x")).isEqualTo(2);
        assertThat(err()).startsWith("error: banner --gradient 'bleu': 'bleu' is not a color");
        assertThat(run("banner", "--width", "-1", "x")).isEqualTo(2);
        assertThat(run("banner")).isEqualTo(2);
    }

    @Test
    void recordErrors() {
        assertThat(runWithInput("x", "record", "--here", "--dir", tmp.toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: record: --here and --dir both say where to save; give one of them\n");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "-o", tmp.resolve("x.bmp").toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: record --output " + tmp.resolve("x.bmp") + ": '.bmp' is not a format of record\n");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--name", "a/b")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --name 'a/b': a name, not a path\n");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--skin", "macso")).isEqualTo(2);
        assertThat(err()).startsWith("error: invalid value for option '--skin': 'macso' is not a skin (did you mean 'macos'?)");
        assertThat(runWithInput("x", "ansi", "--skin", "windows")).isEqualTo(2);
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--mark", "([")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --mark '([': not a regular expression: ");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--speed", "500")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --speed 500.0: from 0.1 to 100\n");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--rows", "1")).isEqualTo(2);
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--idle-limit", "0")).isEqualTo(2);
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--typed", "0")).isEqualTo(2);
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--max-duration", "0")).isEqualTo(2);
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--clip-as", "svg")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --clip-as needs --clip\n");
    }

    private static String[] concat(String[] a, String[] b) {
        String[] all = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    @Test
    void moreRecordOptionsAndErrors() throws IOException {
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--font-size", "0")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --font-size 0");
        assertThat(runWithInput("x", "record", "--dir", tmp.toString(), "--cols", "5")).isEqualTo(2);
        assertThat(err()).startsWith("error: record --cols 5: the width must be from 10 to 1000 columns\n");
        // the recording cannot be written: its folder is a file
        Path file = write(tmp.resolve("a-file"), "x");
        assertThat(runWithInput("x\n", "record", "--dir", file.toString(), "--name", "r")).isEqualTo(1);
        assertThat(err()).startsWith("error: record: ");
        // --typed: lines appear one by one; the text output shows the lines as they are
        Path txt = tmp.resolve("typed/t.txt");
        assertThat(runWithInput(PASS_FAIL, "record", "--dir", tmp.resolve("typed").toString(), "--name", "t",
            "--typed", "0.5", "--no-tee", "-o", txt.toString())).as(err()).isZero();
        assertThat(Files.readString(txt)).isEqualTo("PASS 12\nFAIL 1\n");
    }

    @Test
    void recordToTheClipboard() {
        List<String> copied = new java.util.ArrayList<>();
        ThToolClipboard.Runner realRunner = ThToolClipboard.runner;
        java.util.function.Supplier<ThToolClipboard.Backend> realBackend = ThToolClipboard.backendOfThisSystem;
        ThToolClipboard.backendOfThisSystem = () -> new ThToolClipboard.Linux("xclip");
        ThToolClipboard.runner = (command, env, input, dir) -> copied.add(String.join(" ", command)
            + " <- " + (input == null ? "" : new String(Files.readAllBytes(input), java.nio.charset.StandardCharsets.UTF_8)
                .lines().findFirst().orElse("")));
        try {
            assertThat(runWithInput(PASS_FAIL, "record", "--dir", tmp.toString(), "--name", "c", "--no-tee",
                "--clip", "--clip-as", "text")).as(err()).isZero();
            assertThat(err()).contains("copied to the clipboard as text");
            assertThat(runWithInput(PASS_FAIL, "record", "--dir", tmp.toString(), "--name", "p", "--no-tee", "--clip"))
                .as(err()).isZero();
            assertThat(err()).contains("copied to the clipboard as a PNG image");
            assertThat(runWithInput(PASS_FAIL, "record", "--dir", tmp.toString(), "--name", "h", "--no-tee",
                "--clip", "--clip-as", "html")).as(err()).isZero();
            assertThat(copied).hasSize(3);
            assertThat(copied.get(0)).isEqualTo("xclip -selection clipboard -t UTF8_STRING <- PASS 12");
            assertThat(copied.get(1)).startsWith("xclip -selection clipboard -t image/png <- ");
            assertThat(copied.get(2)).startsWith("xclip -selection clipboard -t text/html <- ");
        } finally {
            ThToolClipboard.runner = realRunner;
            ThToolClipboard.backendOfThisSystem = realBackend;
        }
    }

    @Test
    void moreAnsiOptionsAndErrors() throws IOException {
        assertThat(runWithInput(RED_FRAGMENT, "ansi", "--typed", "0")).isEqualTo(2);
        assertThat(err()).startsWith("error: ansi --typed 0");
        Path gif = tmp.resolve("red.gif");
        assertThat(runWithInput(RED_FRAGMENT, "ansi", "--typed", "0.2", "-o", gif.toString())).as(err()).isZero();
        assertThat(Files.readAllBytes(gif)).startsWith('G', 'I', 'F');
        assertThat(err()).contains("wrote " + gif);
        Path broken = write(tmp.resolve("broken.cast"), "{\"version\": 2, \"width\": 80, \"height\": 24}\n[1.0, \"o\"\n");
        assertThat(run("ansi", broken.toString())).isEqualTo(1);
        assertThat(err()).startsWith("error: ansi: " + broken + ": ").contains("asciicast");
    }

    @Test
    void moreEvalOptionsAndErrors() {
        assertThat(run("eval", "--clip", "-o", tmp.resolve("x.txt").toString(), "1")).isEqualTo(2);
        assertThat(err()).startsWith("error: --clip and --output cannot be used together");
        assertThat(run("eval", "-f", "text", "--only", "$.a", "#{'a': 1}")).isEqualTo(2);
        assertThat(err()).startsWith("error: --only, --except and --highlight need --format json or yaml");
        assertThat(run("eval", "-f", "json", "--only", "$[", "#{'a': 1}")).isEqualTo(2);
        assertThat(err()).startsWith("error: not a JsonPath: $[\n").doesNotContain("Exception");
        assertThat(run("eval", "-f", "json", "--highlight", "$.a", "#{'a': 1, 'b': 2}")).as(err()).isZero();
        assertThat(out()).contains("\"a\": 1").contains("\"b\": 2");
        assertThat(run("eval", "-f", "yaml-html", "#{'a': 1}")).as(err()).isZero();
        assertThat(out()).startsWith("<!DOCTYPE html>").contains("<title>th-tool eval #{&#39;a&#39;: 1}</title>");
        assertThat(run("eval", "-f", "json-svg", "#{'a': 1}")).as(err()).isZero();
        assertThat(out()).startsWith("<svg").contains("$ th-tool eval #{&#39;a&#39;: 1}");
        assertThat(run("eval", "--read-only", "kee", "1")).isEqualTo(2);
        assertThat(err()).contains("'kee' is not a way to show read-only properties (did you mean 'key'?)");
    }

    @Test
    void propertiesThatCannotBeRead() {
        assertThat(ThToolData.read(ThToolData.Format.PROPERTIES, "b=2\na=1\n", "x"))
            .isEqualTo(java.util.Map.of("a", "1", "b", "2"));
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> ThToolData.read(ThToolData.Format.PROPERTIES, "a=\\u00zz", "--var-file p=p.properties"))
            .isInstanceOf(ThToolException.class)
            .hasMessageStartingWith("--var-file p=p.properties: not a .properties file: ");
        java.io.InputStream failing = new java.io.InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("disk on fire");
            }
        };
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ThToolData.read(ThToolData.Format.JSON, failing, "f.json"))
            .isInstanceOf(ThToolException.class).hasMessage("f.json: cannot read: disk on fire");
    }

    @Test
    void replayErrors() throws IOException {
        String header = "{\"version\": 2, \"width\": 40, \"height\": 5}";
        Path good = write(tmp.resolve("g.cast"), header + "\n[0.1, \"o\", \"no new line\"]\n");
        assertThat(run("replay", good.toString(), "--idle-limit", "0")).isEqualTo(2);
        assertThat(err()).startsWith("error: replay --idle-limit 0.0: more than 0 and at most 3600 seconds\n");
        assertThat(run("replay", good.toString(), "--typed", "61")).isEqualTo(2);
        assertThat(err()).startsWith("error: replay --typed 61.0: more than 0 and at most 60 seconds\n");
        ThymeleafToolReplay.Sleeper real = ThymeleafToolReplay.sleeper;
        ThymeleafToolReplay.sleeper = seconds -> { };
        try {
            assertThat(run("replay", good.toString())).as(err()).isZero();
            assertThat(out()).as("the last line ends").isEqualTo("no new line\n");
            Path notAnEvent = write(tmp.resolve("e.cast"), header + "\n[0.1, \"o\", \"a\"]\n{\"o\": \"b\"}\n");
            assertThat(run("replay", notAnEvent.toString())).isEqualTo(1);
            assertThat(err()).startsWith("error: replay: " + notAnEvent + ", line 3: an event is [time, code, data], not {\"o\": \"b\"}\n");
            Path notJson = write(tmp.resolve("j.cast"), header + "\n[0.1, \"o\", \"a\"\n");
            assertThat(run("replay", notJson.toString())).isEqualTo(1);
            assertThat(err()).startsWith("error: replay: " + notJson + ": not JSON: ");
            assertThat(run("replay", notJson.toString(), "--last")).isEqualTo(1);
            assertThat(err()).startsWith("error: replay: " + notJson + ": ");
        } finally {
            ThymeleafToolReplay.sleeper = real;
        }
    }

    @Test
    void theMcpServerAnswersUntilTheInputEnds() {
        PrintStream before = System.out;
        assertThat(runWithInput("", "mcp")).as(err()).isZero();
        assertThat(System.out).as("the standard output is given back").isSameAs(before);
    }

    @Test
    void moreDiffFormats() throws IOException {
        Path before = write(tmp.resolve("b.yaml"), "name: demo\nversion: 1\n");
        Path after = write(tmp.resolve("a.yaml"), "name: demo\nversion: 2\n");
        assertThat(run("--color", "always", "diff", "-f", "json", before.toString(), after.toString())).as(err()).isZero();
        assertThat(out()).contains("\u001B[").contains("version");
        assertThat(run("diff", "-f", "json-html", before.toString(), after.toString())).as(err()).isZero();
        assertThat(out()).startsWith("<!DOCTYPE html>").contains("<title>th-tool diff " + before + " " + after + "</title>");
    }

    @Test
    void aFileThatCannotBeWritten() throws IOException {
        Path file = write(tmp.resolve("plain-file"), "x");
        Path inside = file.resolve("out.txt");     // its folder is a file
        assertThat(run("eval", "-o", inside.toString(), "1 + 2")).isEqualTo(1);
        assertThat(err()).startsWith("error: cannot write '" + inside + "': ");
        assertThat(runWithInput(RED_FRAGMENT, "ansi", "-o", file.resolve("out.png").toString())).isEqualTo(1);
        assertThat(err()).startsWith("error: cannot write '" + file.resolve("out.png") + "': ");
    }

    @Test
    void moreExampleOptions() throws IOException {
        assertThat(run("example", "build-info", "--input", tmp.resolve("nope.jar").toString())).isEqualTo(2);
        assertThat(err()).startsWith("error: --input " + tmp.resolve("nope.jar") + ": no such file\n");
        Path txt = tmp.resolve("runtime.txt");
        assertThat(run("example", "runtime-info", "-f", "text", "-o", txt.toString())).as(err()).isZero();
        assertThat(err()).contains("wrote " + txt);
        assertThat(Files.readString(txt)).isNotBlank();
    }

    @Test
    void constantsOfANamespaceAndTheirTypos() {
        assertThat(run("eval", "cu.Math.PI")).as(err()).isZero();
        assertThat(out()).startsWith("3.14159");
        assertThat(run("eval", "cu.Math.PE")).isEqualTo(1);
        assertThat(err()).startsWith("error: cu.Math has no 'PE' - did you mean cu.Math.E or cu.Math.PI or cu.Math.pow?\n");
    }

    @Test
    void aPathWithACharacterThatIsNotAllowed() {
        assertThat(run("--var-file", "x=a!b.json", "eval", "x")).isEqualTo(2);
        assertThat(err()).startsWith("error: --var-file x=a!b.json: the path 'a!b.json' has a character that is not allowed\n"
            + "  hint: a path has no '<', '>', '!', '$' or '=', for example: --var-file person=data/person.json\n");
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "no POSIX rights to take away")
    void aFileThatCannotBeRead() throws IOException {
        Path secret = write(tmp.resolve("secret.json"), "{\"a\": 1}");
        Files.setPosixFilePermissions(secret, java.util.Set.of());
        try {
            org.junit.jupiter.api.Assumptions.assumeFalse(Files.isReadable(secret), "root reads any file");
            assertThat(run("--var-file", "s=" + secret, "eval", "s")).isEqualTo(1);
            assertThat(err()).startsWith("error: --var-file s=" + secret + ": cannot read: ");
        } finally {
            Files.setPosixFilePermissions(secret, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        }
    }

    private int runWithInput(String input, String... args) {
        java.io.InputStream stdin = System.in;
        System.setIn(new java.io.ByteArrayInputStream(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        try {
            return run(args);
        } finally {
            System.setIn(stdin);
        }
    }

    private int run(String... args) {
        return runIn(varsDir, args);
    }

    private int runIn(Path vars, String... args) {
        sbOut.clear();
        sbErr.clear();
        List<String> all = new ArrayList<>(List.of("--vars-dir", vars.toString()));
        all.addAll(List.of(args));
        return ThymeleafTool.executeMain(all.toArray(String[]::new));
    }

    private String out() {
        return sbOut.toString().replace("\r\n", "\n");  // th-tool prints \r\n on Windows
    }

    private String err() {
        return sbErr.toString().replace("\r\n", "\n");
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    // ------------------------------------------------------------------------------------------------

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void captureOutput() {
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
