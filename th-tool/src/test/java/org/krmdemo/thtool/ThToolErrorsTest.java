package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.krmdemo.core.dump.StringBuilderOut;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A typo in a template must be easy to find and fix: every report names the file, line and column, shows the
 * line with a caret under the wrong name, and says what to write instead.
 */
class ThToolErrorsTest {

    @TempDir
    Path tmp;

    /** processes one template line (after a first, correct line) and returns stderr */
    private String processLine(String templateLine, String... options) throws IOException {
        Path template = tmp.resolve("page.html");
        Files.writeString(template, "<p>first line is fine: [(${cu.splitWordsList('ab cd')})]</p>\n" + templateLine + "\n");
        Path page = tmp.resolve("page.json");
        Files.writeString(page, "{\"title\": \"Torricelli\", \"author\": null}");
        List<String> args = new java.util.ArrayList<>(List.of(options));
        args.addAll(List.of("--var-file", "page=" + page, "process", template.toString()));
        int exitCode = ThymeleafTool.executeMain(args.toArray(String[]::new));
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isEqualTo(1);
        return sbErr.toString().replace("\r\n", "\n");
    }

    /** the caret line must point exactly at {@code token} in the source line printed above it */
    private static void assertCaretUnder(String report, String token) {
        List<String> lines = report.lines().toList();
        for (int i = 0; i + 1 < lines.size(); i++) {
            String next = lines.get(i + 1);
            int caret = next.indexOf('^');
            if (lines.get(i).matches("\\s+\\d* \\| .*") && caret > 0) {
                assertThat(lines.get(i).substring(caret)).as("caret line in:%n%s", report).startsWith(token);
                assertThat(next.substring(caret).strip()).isEqualTo("^".repeat(token.length()));
                return;
            }
        }
        throw new AssertionError("no source line with a caret in:\n" + report);
    }

    @Test
    void misspelledCuFunction() throws IOException {
        String report = processLine("<p>[(${cu.splitWordList(page.title)})]</p>");
        assertThat(report)
            .contains("page.html:2:")
            .contains("cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?")
            .contains("(--debug or TH_TOOL_DEBUG=1 for details)")
            .doesNotContain("\tat ");   // compact: no stack trace
        assertCaretUnder(report, "splitWordList");
    }

    @Test
    void misspelledNamespace() throws IOException {
        String report = processLine("<p>[(${cu.Strinks.splitWordsList('ab')})]</p>");
        assertThat(report).contains("did you mean cu.Strings");
        assertCaretUnder(report, "Strinks");
    }

    @Test
    void misspelledVariable() throws IOException {
        String report = processLine("<h1>[(${pgae.title})]</h1>");
        assertThat(report).contains("unknown variable 'pgae' - did you mean 'page'?");
        assertCaretUnder(report, "pgae");
    }

    @Test
    void nullInTheMiddle() throws IOException {
        String report = processLine("<i>[(${page.author.name})]</i>");
        assertThat(report)
            .contains("'page.author' is null, so .name cannot be used")
            .contains("th:if=\"${page.author != null}\"");
        assertCaretUnder(report, "name");
    }

    @Test
    void misspelledPropertyOfAnObject() throws IOException {
        String report = processLine("<b>[(${cu.rt.javVersion})]</b>");
        assertThat(report).contains("CuRuntime has no property 'javVersion' - did you mean 'javaVersion'?");
        assertCaretUnder(report, "javVersion");
    }

    @Test
    void misspelledMethodOfAnObject() throws IOException {
        String report = processLine("<b>[(${page.title.toUperCase()})]</b>");
        assertThat(report).contains("String has no method 'toUperCase' - did you mean 'toUpperCase'?");
        assertCaretUnder(report, "toUperCase");
    }

    @Test
    void wrongArgumentsListTheSignatures() throws IOException {
        String report = processLine("<b>[(${cu.greet('ab', 1, 2)})]</b>");
        assertThat(report)
            .contains("cu.greet(String, Integer, Integer) matches no method; there are:")
            .contains("SampleUtils.greet(String) : String")
            .contains("SampleUtils.greet(String, int) : String");
        assertCaretUnder(report, "greet");
    }

    @Test
    void exceptionInsideUtility() throws IOException {
        String report = processLine("<b>[(${cu.requiredNonBlank('   ')})]</b>");
        assertThat(report).contains("requiredNonBlank").contains("failed with IllegalArgumentException");
        assertCaretUnder(report, "requiredNonBlank");
    }

    @Test
    void syntaxError() throws IOException {
        String report = processLine("<b>[(${cu.splitWordsList('ab'})]</b>");
        assertThat(report).contains("syntax error in").contains("1 '(' not closed");
    }

    @Test
    void forbiddenStaticCallPointsToCu() throws IOException {
        String report = processLine("<b>[(${@java.util.Arrays@asList('ab')})]</b>");
        assertThat(report).contains("forbidden").contains("cu.Arrays.asList(...)");
    }

    @Test
    void ansiTemplateKeepsTheCaretAligned() throws IOException {
        String report = processLine("\u001B[31m\t[(${cu.nope})]\u001B[0m");
        assertThat(report).contains("\\e[31m").doesNotContain("\u001B");
        assertCaretUnder(report, "nope");
    }

    @Test
    void debugShowsEverything() throws IOException {
        String report = processLine("<p>[(${cu.splitWordList('ab')})]</p>", "--debug");
        assertThat(report)
            .contains("did you mean cu.splitWordsList(...)?")
            .contains("details (most specific last):")
            .contains("org.krmdemo.thtool.cu.CuException")
            .contains("stack trace:")
            .doesNotContain("for details)");
    }

    @Test
    void evalShowsTheExpression() {
        int exitCode = ThymeleafTool.executeMain("eval", "cu.splitWordList('ab')");
        assertThat(exitCode).isEqualTo(1);
        assertThat(sbErr.toString().replace("\r\n", "\n")).contains("did you mean cu.splitWordsList(...)?");
        assertCaretUnder(sbErr.toString().replace("\r\n", "\n"), "splitWordList");
    }

    @Test
    void processDirReportsEveryBrokenTemplate() throws IOException {
        Path in = Files.createDirectories(tmp.resolve("in"));
        Files.writeString(in.resolve("good.html"), "<p>[(${cu.Math.max(3, 7)})]</p>");
        Files.writeString(in.resolve("bad1.html"), "<p>\n[(${cu.nope1})]</p>");
        Files.writeString(in.resolve("bad2.html"), "<p>[(${cu.nope2()})]</p>");
        int exitCode = ThymeleafTool.executeMain("process-dir",
            "--input-dir", in.toString(), "--output-dir", tmp.resolve("out").toString());
        assertThat(exitCode).isEqualTo(1);
        assertThat(sbErr.toString().replace("\r\n", "\n"))
            .contains("bad1.html:2:").contains("cu has no 'nope1'")
            .contains("bad2.html:1:").contains("cu has no 'nope2'")
            .contains("2 of 3 templates failed");
        assertThat(tmp.resolve("out/good.html")).hasContent("<p>7</p>");
    }

    @Test
    void visibleControlCharacters() {
        assertThat(ThToolErrors.visible("a\tb\u001B[1mc\r\u0007")).isEqualTo("a    b\\e[1mc\\u0007");
    }

    // --------------------------------------------------------------------------------------------

    /** th-tool eval with a broken expression: the error report on the standard error */
    private String evalError(String... args) {
        sbErr.clear();
        int exitCode = ThymeleafTool.executeMain(args);
        assertThat(exitCode).as("exit code; stderr: %s", sbErr).isEqualTo(1);
        return sbErr.toString().replace("\r\n", "\n");
    }

    @Test
    void evalSyntaxErrorsSayWhatIsNotClosed() {
        assertThat(evalError("eval", "{1, [2"))
            .contains("syntax error in '{1, [2'").contains("hint: 1 '[' not closed, 1 '{' not closed");
        assertThat(evalError("eval", "(1 + 2]}"))
            .contains("hint: 1 '(' not closed, 1 ']' too many, 1 '}' too many");
        assertThat(evalError("eval", "'abc")).contains("hint: a ' quote is not closed");
    }

    @Test
    void evalWithDebugShowsTheChainAndTheTrace() {
        assertThat(evalError("--debug", "eval", "cu.splitWordList('ab')"))
            .contains("did you mean cu.splitWordsList(...)?")
            .contains("details (most specific last):").contains("stack trace:\n    ")
            .doesNotContain("for details)");
    }

    @Test
    void aMissingFragmentNamesItsPath() throws IOException {
        String report = processLine("<div th:replace=\"~{no-such-fragment :: part}\"></div>");
        assertThat(report).contains("no-such-fragment")
            .contains("hint: check the path of the template or fragment; paths are relative to the current directory");
    }

    @Test
    void aLongLineIsCutAroundTheError() throws IOException {
        String report = processLine("<p>" + "a long text before the error, ".repeat(6) + "[(${cu.nope})]"
            + " and a long text after it".repeat(6) + "</p>");
        String source = report.lines().filter(l -> l.matches("\\s+\\d* \\| .*")).findFirst().orElseThrow();
        assertThat(source).as(report).contains("...").contains("cu.nope");
        assertThat(source.length()).as(report).isLessThan(130);
        assertCaretUnder(report, "nope");
    }

    @Test
    void anyOtherFailureIsNamedByItsClass() {
        assertThat(ThToolErrors.report(new IllegalStateException("boom"), List.of(), false))
            .startsWith("error: IllegalStateException: boom\n").contains("for details)");
        ThToolException same = new ThToolException("as it is");
        assertThat(ThToolErrors.exception(same, List.of(), true, "1 + 1")).isSameAs(same);
    }

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static StringBuilderOut sbErr = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;
    final static PrintStream stdErr = System.err;

    @BeforeEach
    void capture() {
        sbOut.clear();
        sbErr.clear();
        System.setOut(sbOut);
        System.setErr(sbErr);
    }

    @AfterEach
    void restore() {
        System.setOut(stdOut);
        System.setErr(stdErr);
    }
}
