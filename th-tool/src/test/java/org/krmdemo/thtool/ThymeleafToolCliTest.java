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
        assertThat(out()).isEqualTo("Ann y fast");
    }

    @Test
    void evalOfEmptyBlankAndEmptyObject() {
        assertThat(run("eval", "noSuchVariable")).isZero();
        assertThat(out()).contains("<< the result is empty>>");
        assertThat(run("eval", "' '")).isZero();
        assertThat(out()).contains("<< the result is blank>>");
        assertThat(run("eval", "empty")).isZero();
        assertThat(out()).startsWith("{}").contains("<< the result is empty JSON-Object>>");
        assertThat(run("eval", "scalar")).as("a scalar JSON file is not a variable").isZero();
        assertThat(out()).contains("<< the result is empty>>");
    }

    @Test
    void evalIntoFile() throws IOException {
        Path file = tmp.resolve("out/eval.txt");
        assertThat(run("eval", "--output", file.toString(), "1 + 2")).isZero();
        assertThat(Files.readString(file)).isEqualTo("3");
        assertThat(run("eval", "--output", file.toString(), "2 + 2")).as("over an existing file").isZero();
        assertThat(Files.readString(file)).isEqualTo("4");
        assertThat(out()).isEmpty();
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
        assertThat(out()).isEqualTo("from-file from-props from-resource r1 blue true true");
    }

    @Test
    void wrongVariables() {
        assertThat(run("--var-file", "no-equals-sign.json", "eval", "1")).isNotZero();
        assertThat(err()).contains("var-file pair 'no-equals-sign.json' does not match the pattern");
        assertThat(run("--var-file", "x=" + tmp.resolve("missing.json"), "eval", "1")).isNotZero();
        assertThat(err()).contains("does not exist, or not a regular file");
        assertThat(run("--var-res", "x=wrong.txt", "eval", "1")).isNotZero();
        assertThat(err()).contains("var-resource pair 'x=wrong.txt' does not match the pattern");
        assertThat(runIn(tmp.resolve("readme-file-not-dir"), "eval", "1")).isNotZero();
        assertThat(err()).contains("not a directory");
        assertThat(runIn(tmp.resolve("vars/readme.txt"), "eval", "1")).isNotZero();
    }

    @Test
    void blankPropertiesAreNotVariables() throws IOException {
        write(varsDir.resolve("var-opts.properties"), "name=x\nempty=\nspaces=\\u0020\n");
        assertThat(run("eval", "opts.name + ' ' + opts.containsKey('empty') + ' ' + opts.containsKey('spaces')")).isZero();
        assertThat(out()).isEqualTo("x false false");
        write(varsDir.resolve("var-blank.properties"), "only=\n");
        assertThat(run("eval", "blank == null")).as("nothing left: no variable at all").isZero();
        assertThat(out()).isEqualTo("true");
    }

    @Test
    void varsDirWithoutVariables() throws IOException {
        Path none = Files.createDirectories(tmp.resolve("none"));
        write(none.resolve("other.json"), "{}");
        assertThat(runIn(none, "eval", "1 + 1")).isZero();
        assertThat(out()).isEqualTo("2");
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
        assertThat(run("process", "--output", dir.toString(), template.toString()))
            .as("into a directory: not supported, only logged").isZero();
        assertThat(out()).isEmpty();
        assertThat(dir).isEmptyDirectory();
    }

    @Test
    void processMissingTemplate() {
        assertThat(run("process", tmp.resolve("missing.txt").toString())).isEqualTo(-1);
    }

    // ---------------------------------------- process-dir -----------------------------------------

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
        assertThat(out()).contains("\"count-total\": 9").contains("\"COPIED\": 3").contains("\"PROCESSED\": 6");
    }

    @Test
    void processDirEverythingWithoutCleaning() throws IOException {
        Path in = inputSite();
        Path outDir = tmp.resolve("site-out");
        write(outDir.resolve("kept.txt"), "kept");
        assertThat(run("process-dir", "--input-dir", in.toString(), "--output-dir", outDir.toString())).isZero();
        assertThat(outDir.resolve("kept.txt")).exists();
        assertThat(outDir.resolve("image.bin")).as("every file is a template").content().isEqualTo("");
        assertThat(out()).contains("\"PROCESSED\": 9");
    }

    @Test
    void processDirDryRunAndCleaningNothing() throws IOException {
        Path in = inputSite();
        assertThat(run("process-dir", "--input-dir", in.toString())).isZero();
        assertThat(out()).contains("no processing and copying").contains("\"NO_OUTPUT\": 9");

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

    @Test
    void processDirErrors() throws IOException {
        Path in = inputSite();
        assertThat(run("process-dir", "--input-dir", in.resolve("index.html").toString())).isNotZero();
        assertThat(err()).contains("is not a directory");
        assertThat(run("process-dir", "--input-dir", in.toString(), " foo:bar")).isNotZero();
        assertThat(err()).contains("invalid syntax-prefix 'foo:' for path-matcher");
        assertThat(run("process-dir", "--input-dir", in.toString(), " ")).isNotZero();
        assertThat(err()).contains("path-matcher pattern must not be blank");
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
            assertThat(out()).contains("\"count-total\": 0");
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
        return sbOut.toString();
    }

    private String err() {
        return sbErr.toString();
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
