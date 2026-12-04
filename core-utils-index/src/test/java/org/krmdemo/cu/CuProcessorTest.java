package org.krmdemo.cu;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Compiles small sources with the real {@code javac} and {@link CuProcessor}, then reads the index back.
 */
class CuProcessorTest {

    @TempDir
    Path tmp;

    @Test
    void writesSortedIndexThatCuIndexReadsBack() throws Exception {
        Result result = compile(Map.of(
            "demo/TextUtils.java", """
                package demo;
                @org.krmdemo.cu.CU("text")
                public final class TextUtils {
                    public static String slug(String s) { return s.toLowerCase().replace(' ', '-'); }
                }""",
            "demo/Calc.java", """
                package demo;
                public class Calc {
                    @org.krmdemo.cu.CU(flat = false)
                    public static class Inner { public static int twice(int x) { return 2 * x; } }
                }""",
            "demo/Externals.java", """
                package demo;
                @org.krmdemo.cu.CU(include = { java.util.UUID.class, demo.TextUtils.class })
                final class Externals { }""",
            "demo/package-info.java", """
                @org.krmdemo.cu.CU(include = java.util.Objects.class)
                package demo;"""));
        assertThat(result.success()).as(result.messages()).isTrue();

        Path index = result.classes().resolve(CuIndex.RESOURCE);
        assertThat(Files.readAllLines(index)).containsExactly(
            "# utility classes for the template variable 'cu', written by org.krmdemo.cu.CuProcessor",
            "demo.Calc$Inner Inner nested",
            "demo.TextUtils text flat",
            "java.util.Objects Objects nested",
            "java.util.UUID UUID nested");

        try (URLClassLoader loader = new URLClassLoader(new URL[]{result.classes().toUri().toURL()}, null)) {
            List<CuIndex.Entry> entries = CuIndex.load(loader);
            assertThat(entries).extracting(CuIndex.Entry::className, CuIndex.Entry::namespace, CuIndex.Entry::flat)
                .startsWith(
                    org.assertj.core.groups.Tuple.tuple("demo.Calc$Inner", "Inner", false),
                    org.assertj.core.groups.Tuple.tuple("demo.TextUtils", "text", true),
                    org.assertj.core.groups.Tuple.tuple("java.util.Objects", "Objects", false));
            assertThat(Class.forName(entries.get(0).className(), true, loader).getMethod("twice", int.class)
                .invoke(null, 21)).isEqualTo(42);
        }
    }

    @Test
    void rejectsWhatCuCannotUse() throws Exception {
        Result result = compile(Map.of(
            "demo/Bad.java", """
                package demo;
                @org.krmdemo.cu.CU("not-a-name")
                public class Bad { public static void x() {} }""",
            "demo/Hidden.java", """
                package demo;
                @org.krmdemo.cu.CU
                class Hidden { public static void x() {} }""",
            "other/package-info.java", """
                @org.krmdemo.cu.CU
                package other;""",
            "demo/Empty.java", """
                package demo;
                @org.krmdemo.cu.CU
                public class Empty { public void notStatic() {} }"""));
        assertThat(result.success()).isFalse();
        assertThat(result.messages())
            .contains("@CU(\"not-a-name\"): a namespace must be a Java identifier")
            .contains("a @CU class must be public")
            .contains("@CU on a package registers nothing")
            .contains("has no public static methods");
    }

    @Test
    void parsesHandWrittenLines() throws IOException {
        String index = """
            # comment
            org.apache.commons.lang3.StringUtils   StringUtils nested   # trailing comment

            a.b.Outer$Inner
            a.b.Text text
            """;
        List<CuIndex.Entry> entries = CuIndex.parse(
            new ByteArrayInputStream(index.getBytes(StandardCharsets.UTF_8)), "test");
        assertThat(entries).extracting(CuIndex.Entry::toLine).containsExactly(
            "org.apache.commons.lang3.StringUtils StringUtils nested",
            "a.b.Outer$Inner Inner flat",
            "a.b.Text text flat");
        assertThat(entries.get(1).origin()).isEqualTo("test:4");

        assertThatThrownBy(() -> CuIndex.parseLine("a.B x sideways", "f:1"))
            .hasMessage("f:1: the mode must be 'flat' or 'nested', got 'sideways'");
        assertThatThrownBy(() -> CuIndex.parseLine("a.B x flat extra", "f:2"))
            .hasMessageContaining("expected '<class> [namespace] [flat|nested]'");
        assertThatThrownBy(() -> CuIndex.parseLine("a.B 1x", "f:3"))
            .hasMessage("f:3: '1x' is not a valid namespace name");
        assertThat(CuIndex.isName(null)).isFalse();
        assertThat(CuIndex.isName("")).isFalse();
        assertThat(CuIndex.isName("a-b")).isFalse();
        assertThat(CuIndex.isName("_ok1")).isTrue();
        // the Cu prefix of core-utils' entry points is not part of their namespace
        assertThat(CuIndex.namespaceOf("org.krmdemo.core.text.CuStrings")).isEqualTo("Strings");
        assertThat(CuIndex.namespaceOf("org.krmdemo.core.plot.LaTeX")).isEqualTo("LaTeX");
        assertThat(CuIndex.namespaceOf("a.Cup")).isEqualTo("Cup");
        assertThat(CuIndex.namespaceOf("a.Cu")).isEqualTo("Cu");
        assertThat(CuIndex.parseLine("a.b.CuText", "t").namespace()).isEqualTo("Text");
    }

    // --------------------------------------------------------------------------------------------

    record Result(boolean success, String messages, Path classes) {
    }

    private Result compile(Map<String, String> sources) throws IOException {
        Path src = Files.createDirectories(tmp.resolve("src"));
        Path classes = Files.createDirectories(tmp.resolve("classes"));
        sources.forEach((path, code) -> {
            try {
                Path file = src.resolve(path);
                Files.createDirectories(file.getParent());
                Files.writeString(file, code);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager files = javac.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            List<Path> paths = sources.keySet().stream().map(src::resolve).toList();
            JavaCompiler.CompilationTask task = javac.getTask(null, files, diagnostics,
                List.of("-d", classes.toString(), "-classpath", System.getProperty("java.class.path")),
                null, files.getJavaFileObjectsFromPaths(paths));
            task.setProcessors(List.of(new CuProcessor()));
            boolean success = task.call();
            StringBuilder messages = new StringBuilder();
            diagnostics.getDiagnostics().forEach(d -> messages.append(d.getMessage(null)).append('\n'));
            return new Result(success, messages.toString(), classes);
        }
    }
}
