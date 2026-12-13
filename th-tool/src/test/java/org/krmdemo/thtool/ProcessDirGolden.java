package org.krmdemo.thtool;

import org.krmdemo.core.dump.StringBuilderOut;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Golden output of {@code th-tool process-dir}: renders a demo directory and compares every file with the committed
 * expected one. A difference names the file, the first different line and the command that renders the directory
 * again, so an intended change is one command away from being committed.
 */
final class ProcessDirGolden {

    private ProcessDirGolden() {
    }

    /**
     * A demo directory.
     *
     * @param name     the name in the test report
     * @param varsDir  the {@code --vars-dir}
     * @param inputDir the {@code --input-dir}
     * @param expected the committed output, or {@code null} when it cannot be committed (then only runs with different
     *                 {@code --threads} are compared with each other)
     */
    record Demo(String name, Path varsDir, Path inputDir, Path expected) {
        @Override
        public String toString() {
            return name;
        }

        /** @return the command line that renders it into {@code expected} */
        String command() {
            return "th-tool --vars-dir " + slash(varsDir) + " process-dir --input-dir " + slash(inputDir)
                + " --output-dir " + slash(expected) + " --clean-output";
        }
    }

    /**
     * The demo directories of the repository. Left out, and why:
     * <ul>
     *     <li>{@code site/th-test-site}: shows the version, the git history and the build of this repository, which
     *         change with every commit: no expected output is committed, the runs are compared with each other;</li>
     *     <li>{@code site/th-test-inline}, {@code site/th-test-block}: fixtures of {@code ThymeleafFragmentTest},
     *         rendered by a bare Thymeleaf engine with a context object ({@code this.someIntProp}), not by th-tool;</li>
     *     <li>{@code site/th-release-catalog}: the release catalog of this repository, from its git tags.</li>
     * </ul>
     */
    static final List<Demo> DEMOS = List.of(
        new Demo("gallery", Path.of("examples/th-tool/gallery/vars"), Path.of("examples/th-tool/gallery/src"),
            Path.of("examples/th-tool/gallery/rendered")),
        new Demo("viewport", Path.of("examples/th-tool/viewport/vars"), Path.of("examples/th-tool/viewport/src"),
            Path.of("examples/th-tool/viewport/rendered")),
        new Demo("plot-steps", Path.of("examples/th-tool/plot-steps/vars"), Path.of("examples/th-tool/plot-steps/src"),
            Path.of("examples/th-tool/plot-steps/rendered")),
        new Demo("th-test-site", Path.of("site/th-vars"), Path.of("site/th-test-site/original"), null));

    /**
     * Renders a demo with {@code process-dir}, in this JVM.
     *
     * @param demo    the demo
     * @param output  the output directory (cleaned first)
     * @param threads {@code --threads}, or {@code null} for the default
     * @return the standard output, with the output directory replaced by {@code OUT}
     */
    static String render(Demo demo, Path output, Integer threads) {
        List<String> args = new ArrayList<>(List.of("--vars-dir", demo.varsDir().toString(), "process-dir",
            "--input-dir", demo.inputDir().toString(), "--output-dir", output.toString(), "--clean-output"));
        if (threads != null) {
            args.addAll(List.of("--threads", threads.toString()));
        }
        PrintStream out = System.out;
        PrintStream err = System.err;
        StringBuilderOut sbOut = StringBuilderOut.create();
        StringBuilderOut sbErr = StringBuilderOut.create();
        int exitCode;
        try {
            System.setOut(sbOut);
            System.setErr(sbErr);
            exitCode = ThymeleafTool.executeMain(args.toArray(String[]::new));
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
        assertThat(exitCode).as("th-tool %s; stderr:%n%s", String.join(" ", args), sbErr).isZero();
        return sbOut.toString().replace("\r\n", "\n").replace(output.toString(), "OUT");
    }

    /**
     * @param dir a directory
     * @return its files by the relative path (with {@code /}), each as its bytes
     */
    static SortedMap<String, byte[]> files(Path dir) {
        SortedMap<String, byte[]> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                files.put(dir.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return files;
    }

    /**
     * Fails, naming the first difference, when the directories are not the same byte for byte.
     *
     * @param expected the expected output
     * @param actual   what was rendered
     * @param fix      how to make the expected output again, for the message
     */
    static void assertSameFiles(Path expected, Path actual, String fix) {
        SortedMap<String, byte[]> want = files(expected);
        SortedMap<String, byte[]> got = files(actual);
        List<String> missing = want.keySet().stream().filter(name -> !got.containsKey(name)).toList();
        List<String> extra = got.keySet().stream().filter(name -> !want.containsKey(name)).toList();
        if (!missing.isEmpty() || !extra.isEmpty()) {
            fail("%s differs from %s: not rendered %s, not expected %s%nto render it again: %s",
                actual, expected, missing, extra, fix);
        }
        for (String name : want.keySet()) {
            if (!Arrays.equals(want.get(name), got.get(name))) {
                fail("%s/%s is out of date: %s%nto render it again: %s", slash(expected), name,
                    firstDifference(want.get(name), got.get(name)), fix);
            }
        }
    }

    /** @return the first different line of two texts, with its number */
    static String firstDifference(byte[] expected, byte[] actual) {
        String[] a = new String(expected, StandardCharsets.UTF_8).split("\n", -1);
        String[] b = new String(actual, StandardCharsets.UTF_8).split("\n", -1);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            String x = i < a.length ? a[i] : "(no line)";
            String y = i < b.length ? b[i] : "(no line)";
            if (!x.equals(y)) {
                return String.format("line %d%n  expected: %s%n  rendered: %s", i + 1, clip(x), clip(y));
            }
        }
        return "the same lines, different bytes (line ends?)";
    }

    private static String clip(String line) {
        return line.length() > 160 ? line.substring(0, 160) + "..." : line;
    }

    private static String slash(Path path) {
        return path.toString().replace('\\', '/');
    }
}
