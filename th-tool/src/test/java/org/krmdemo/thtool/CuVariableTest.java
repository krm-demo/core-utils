package org.krmdemo.thtool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.StringBuilderOut;
import org.krmdemo.thtool.cu.CuRegistry;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;

import java.io.PrintStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The template variable {@code cu} through real Thymeleaf templates (OGNL), the way users write them.
 */
class CuVariableTest {

    private final ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register);

    private String render(String expression) {
        return tt.processTemplateContent("[(${" + expression + "})]");
    }

    @Test
    void flatFunctionsOfCoreUtils() {
        assertThat(render("cu.splitWordsList('a b  c')")).isEqualTo("[a, b, c]");
        assertThat(render("cu.hasNoNewLineAtTheEnd('abc')")).isEqualTo("true");
    }

    @Test
    void sameFunctionThroughItsNamespace() {
        assertThat(render("cu.MoreStrings.splitWordsList('a b')")).isEqualTo("[a, b]");
        assertThat(render("cu.morestrings.splitWordsList('a b')")).isEqualTo("[a, b]");
        assertThat(render("cu.MoreStrings")).startsWith("cu.MoreStrings = org.krmdemo.core.text.MoreStrings");
    }

    @Test
    void userUtilityFoundThroughTheIndexOfTheAnnotationProcessor() {
        assertThat(render("cu.greet('World')")).isEqualTo("Hello, World!");
        assertThat(render("cu.greet('Hi', 2)")).isEqualTo("Hello, Hi! Hello, Hi!");
        assertThat(render("cu.sample.join('ab', 'cd', 'ef')")).isEqualTo("ab+cd+ef");
        assertThat(render("cu.square(12)")).isEqualTo("144");
        assertThat(render("cu.answer")).isEqualTo("42");
        assertThat(render("cu.sample.answer")).isEqualTo("42");
        // the project's own class is earlier on the class path, so it overrides the library one;
        // the library one stays reachable through its namespace
        assertThat(render("cu.splitWords('ab cd')")).isEqualTo("[overridden by SampleUtils]");
        assertThat(render("cu.MoreStrings.splitWords('ab cd').count()")).isEqualTo("2");
        assertThat(CoreUtilsHelper.fromCtx(tt.varsCtx).registry().warnings())
            .anyMatch(w -> w.contains("splitWords(String)") && w.contains("MoreStrings"));
    }

    @Test
    void namespaceIsOptional() {
        assertThat(render("cu.capitalize('hello')")).isEqualTo("Hello");            // StringUtils (registered first)
        assertThat(render("cu.max(3, 7)")).isEqualTo("7");                          // Math
        assertThat(render("cu.capitalizeFully('th tool rocks')")).isEqualTo("Th Tool Rocks"); // WordUtils
        assertThat(render("cu.randomUUID().toString().length()")).isEqualTo("36");  // UUID
        assertThat(render("cu.WordUtils.capitalize('ab cd')")).isEqualTo("Ab Cd"); // the namespace decides
    }

    @Test
    void jdkAndCommonsUnderTheirOwnNames() {
        assertThat(render("cu.Math.max(3, 7)")).isEqualTo("7");
        assertThat(render("cu.math.abs(-5)")).isEqualTo("5");
        assertThat(render("cu.String.join(', ', cu.Arrays.asList('ab', 'cd'))")).isEqualTo("ab, cd");
        assertThat(render("cu.Objects.requireNonNullElse(null, 'fallback')")).isEqualTo("fallback");
        assertThat(render("cu.List.of('xx', 'yy').size()")).isEqualTo("2");
        assertThat(render("cu.Duration.ofMinutes(90).toHours()")).isEqualTo("1");
        assertThat(render("cu.LocalDate.of(2026, 12, 3).getDayOfWeek()")).isEqualTo("THURSDAY");
        assertThat(render("cu.StringUtils.capitalize('hello')")).isEqualTo("Hello");
        assertThat(render("cu.WordUtils.capitalizeFully('th tool rocks')")).isEqualTo("Th Tool Rocks");
        assertThat(render("cu.DurationFormatUtils.formatDurationWords(3723000, true, true)"))
            .isEqualTo("1 hour 2 minutes 3 seconds");
        // the same static call the "standard" way is refused by Thymeleaf 3.1
        assertThatThrownBy(() -> render("@java.util.Arrays@asList('ab')")).hasStackTraceContaining("forbidden");
    }

    @Test
    void environmentSystemPropertiesRuntime() {
        assertThat(render("cu.env.PATH")).isEqualTo(System.getenv("PATH"));
        assertThat(render("cu.env('CU_TEST_NO_SUCH_VARIABLE', 'local')")).isEqualTo("local");
        assertThat(render("cu.sys['java.version']")).isEqualTo(System.getProperty("java.version"));
        assertThat(render("cu.sys('cu.test.no.such.property', 'gh-pages')")).isEqualTo("gh-pages");
        assertThat(render("cu.rt.pid")).isEqualTo(String.valueOf(ProcessHandle.current().pid()));
        assertThat(render("cu.rt.processors")).isEqualTo(String.valueOf(Runtime.getRuntime().availableProcessors()));
        assertThat(render("cu.now")).startsWith("20");
        assertThat(render("cu.yaml(cu.rt).text()")).contains("javaVersion:");
    }

    @Test
    void ownMethodsKeepWorking() {
        assertThat(render("cu.yaml(#{'a': 1}).text()")).isEqualTo("a: 1");
        assertThat(render("cu.json(#{'a': 1}).text()")).isEqualTo("{\n  \"a\": 1\n}");
        assertThat(render("cu.dumpAsJsonTxt(cu.List.of(1))")).contains("1");
    }

    @Test
    void helpAndFriendlyErrors() {
        String help = render("cu.help");
        assertThat(help)
            .contains("built-in: env, env(name, default), sys")
            .contains("cu.MoreStrings = org.krmdemo.core.text.MoreStrings")
            .contains("splitWordsList(String) : List<String>")
            .contains("cu.Math = java.lang.Math")
            .contains("cu.sample = org.krmdemo.thtool.cu.SampleUtils");
        assertThatThrownBy(() -> render("cu.splitWordList('a b')"))
            .hasStackTraceContaining("cu has no 'splitWordList' - did you mean cu.splitWordsList(...)?");
        assertThatThrownBy(() -> render("cu.MoreStrinks"))
            .hasStackTraceContaining("did you mean cu.MoreStrings?");
        assertThat(render("cu.which('capitalize')"))
            .startsWith("cu.capitalize(...) picks by the arguments one of")
            .contains("StringUtils.capitalize(String) : String")
            .contains("WordUtils.capitalize(String, char[]) : String")
            .contains("shadowed, reachable through the namespace: cu.WordUtils.capitalize(...)");
        assertThat(render("cu.which('Math')")).isEqualTo("cu.Math is the namespace of java.lang.Math\n");
        assertThat(render("cu.which('capitalise')")).contains("did you mean capitalize");
    }

    @Test
    void classAddedLikeTheCommandLineOption() {
        CuRegistry registry = CoreUtilsHelper.fromCtx(tt.varsCtx).registry();
        registry.add("clash=org.krmdemo.thtool.cu.ClashUtils", getClass().getClassLoader());
        registry.add("fmt=java.time.format.DateTimeFormatter", getClass().getClassLoader());
        assertThat(render("cu.clash.greet('Bob')")).isEqualTo("Hi Bob");
        assertThat(render("cu.greet('Bob')")).isEqualTo("Hello, Bob!");   // namespace only: the flat one is unchanged
        assertThat(render("cu.LocalDate.of(2026, 12, 3).format(cu.fmt.ofPattern('yyyy-MMM-dd'))"))
            .isEqualTo("2026-Dec-03");
        assertThatThrownBy(() -> registry.add("no.such.Clazz", getClass().getClassLoader()))
            .hasMessageContaining("is not on the class path");
        assertThatThrownBy(() -> registry.add("bad-name=java.lang.Math", getClass().getClassLoader()))
            .hasMessageContaining("not a valid namespace name");
    }

    @Test
    void commandLineOption() {
        int exitCode = ThymeleafTool.executeMain(
            "--cu", "clash=org.krmdemo.thtool.cu.ClashUtils", "eval", "cu.clash.greet('cli')");
        assertThat(exitCode).isZero();
        assertThat(sbOut.toString().strip()).isEqualTo("Hi cli");
    }

    // --------------------------------------------------------------------------------------------

    final static StringBuilderOut sbOut = StringBuilderOut.create();
    final static PrintStream stdOut = System.out;

    @BeforeEach
    void captureOut() {
        sbOut.clear();
        System.setOut(sbOut);
    }

    @AfterEach
    void restoreOut() {
        System.setOut(stdOut);
    }
}
