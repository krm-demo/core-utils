package org.krmdemo.thtool;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * th-tool tells what it sees of the system it runs on, in every shell of this machine (bash, zsh, and cmd.exe on
 * Windows), and every value is checked:
 * <ul>
 *     <li>against the JVM of this test, on the same machine: the system, the separators, the home directory;</li>
 *     <li>against the operating system the CI job is meant for ({@code CU_EXPECTED_OS}: {@code linux},
 *     {@code macos} or {@code windows}; {@code CU_EXPECTED_DISTRO}: {@code ID} or {@code ID_LIKE} of
 *     {@code /etc/os-release}, like {@code ubuntu} or {@code rhel}): a job that runs somewhere else fails;</li>
 *     <li>the working directory, {@code PATH} (the directory of the launcher is in it; the variable is {@code Path} on
 *     Windows, and {@code cu.env.PATH} must find it), and text that is not ASCII ({@code x² − 1}, in UTF-8).</li>
 * </ul>
 * The dump goes to {@code build/reports/th-tool-environment/environment.md} (system property
 * {@code th-tool.env.report}): the workflow {@code os-matrix} puts it on the summary page of its run.
 */
@Tag("cli-examples")
class ThToolEnvironmentIT {

    /** what th-tool dumps; the strings are in single quotes, the same in bash, zsh and cmd.exe */
    static final String EXPRESSION = "#{"
        + "'os.name': cu.sys['os.name'], 'os.version': cu.sys['os.version'], 'os.arch': cu.sys['os.arch'],"
        + " 'java.version': cu.sys['java.version'], 'java.vendor': cu.sys['java.vendor'],"
        + " 'file.separator': cu.sys['file.separator'], 'path.separator': cu.sys['path.separator'],"
        + " 'line.separator': cu.sys['line.separator'], 'stdout.encoding': cu.sys['stdout.encoding'],"
        + " 'user.home': cu.sys['user.home'], 'user.dir': cu.sys['user.dir'],"
        + " 'shell': cu.env('SHELL', 'none'), 'latex': cu.latex('x^2 - 1').toString(),"
        + " 'PATH': cu.env.PATH.split(cu.sys['path.separator'])}";

    static final String JSON = "th-tool eval --format json \"" + EXPRESSION + "\"";
    static final String YAML = "th-tool eval --format yaml \"" + EXPRESSION + "\"";

    static final ObjectMapper MAPPER = new JsonMapper();
    static final StringBuilder REPORT = new StringBuilder();

    @TempDir
    static Path root;

    @BeforeAll
    static void header() throws IOException, InterruptedException {
        String label = System.getenv().getOrDefault("CU_OS_LABEL", System.getProperty("os.name"));
        REPORT.append("## th-tool on ").append(label).append("\n\n");
        Map<String, String> facts = new LinkedHashMap<>();
        facts.put("os.name / os.version / os.arch", System.getProperty("os.name") + " / "
            + System.getProperty("os.version") + " / " + System.getProperty("os.arch"));
        String distro = osRelease().getOrDefault("PRETTY_NAME", "");
        if (!distro.isEmpty()) {
            facts.put("/etc/os-release", distro);
        }
        facts.put("th-tool", Shells.thToolCommand().isEmpty() ? "the launcher of installDist" : Shells.thToolCommand());
        Shells.Shell shell = Shells.posix().getFirst();
        facts.put("th-tool --version", firstLine(Shells.run(shell, "th-tool --version", dir()).out()));
        if (Shells.thToolCommand().startsWith("jbang")) {
            Shells.Result jbang = Shells.run(shell, "jbang --version", dir());
            facts.put("jbang --version", firstLine(jbang.out().isBlank() ? jbang.err() : jbang.out()));
        }
        facts.put("shells", String.join(", ", shells().stream().map(Shells.Shell::name).toList()));
        REPORT.append("| | |\n|---|---|\n");
        facts.forEach((k, v) -> REPORT.append("| ").append(k).append(" | `").append(v).append("` |\n"));
        REPORT.append('\n');
    }

    @AfterAll
    static void writeReport() throws IOException {
        Path dir = Path.of(System.getProperty("th-tool.env.report", "build/reports/th-tool-environment"));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("environment.md"), REPORT);
        System.out.println(REPORT);
    }

    static List<Shells.Shell> shells() {
        List<Shells.Shell> shells = new ArrayList<>(Shells.posix());
        shells.addAll(Shells.cmd());
        return shells;
    }

    @TestFactory
    Stream<DynamicTest> thToolSeesTheSystemItRunsOn() {
        return shells().stream().map(shell -> DynamicTest.dynamicTest(shell.name() + ": " + JSON, () -> check(shell)));
    }

    private void check(Shells.Shell shell) throws IOException, InterruptedException {
        Path dir = dir();
        Shells.Result json = Shells.run(shell, JSON, dir);
        String report = json.report();
        assertThat(json.exitCode()).as("exit code of%n%s", report).isZero();
        assertThat(json.errLines()).as("stderr of%n%s", report).isEmpty();
        JsonNode env = MAPPER.readTree(json.out());

        // the same machine as the JVM of this test
        for (String name : List.of("os.name", "os.arch", "file.separator", "path.separator", "line.separator", "user.home")) {
            String expected = System.getProperty(name);
            if (name.equals("os.name") && expected.startsWith("Windows")) {
                // a native binary names newer Windows by an older table ("Windows Server 2022" on 2025)
                assertThat(env.path(name).asString()).as("%s of%n%s", name, report).startsWith("Windows");
                continue;
            }
            assertThat(env.path(name).asString()).as("%s of%n%s", name, report).isEqualTo(expected);
        }
        assertThat(Runtime.Version.parse(env.path("java.version").asString()).feature()).as("Java of th-tool").isGreaterThanOrEqualTo(21);
        assertThat(Path.of(env.path("user.dir").asString()).toRealPath()).as("the working directory").isEqualTo(dir.toRealPath());

        // the system the CI job is meant for
        String expectedOs = System.getenv().getOrDefault("CU_EXPECTED_OS", "");
        if (!expectedOs.isEmpty()) {
            String osName = env.path("os.name").asString().toLowerCase(Locale.ROOT);
            assertThat(osName).as("os.name on %s", expectedOs).startsWith(switch (expectedOs) {
                case "macos" -> "mac os x";
                case "windows" -> "windows";
                default -> expectedOs;
            });
        }
        String expectedDistro = System.getenv().getOrDefault("CU_EXPECTED_DISTRO", "");
        if (!expectedDistro.isEmpty()) {
            Map<String, String> osRelease = osRelease();
            assertThat(osRelease.getOrDefault("ID", "") + " " + osRelease.getOrDefault("ID_LIKE", ""))
                .as("ID and ID_LIKE of /etc/os-release: %s", osRelease).containsIgnoringCase(expectedDistro);
        }

        // PATH: the directory of the launcher is in it (cu.env.PATH finds the variable Path of Windows too)
        JsonNode path = env.path("PATH");
        assertThat(path.isArray() && path.size() > 1).as("PATH of%n%s", report).isTrue();
        // (not always the first item: the bash of Git for Windows puts its own directories in front)
        List<String> items = new ArrayList<>();
        path.forEach(item -> items.add(item.asString()));
        assertThat(items).as("PATH of%n%s", report)
            .anySatisfy(item -> assertThat(Path.of(item).getFileName()).hasToString(".bin"));

        // text that is not ASCII arrives as it is (UTF-8)
        assertThat(env.path("latex").asString()).as("cu.latex of%n%s", report).isEqualTo("x² − 1");

        Shells.Result yaml = Shells.run(shell, YAML, dir);
        assertThat(yaml.exitCode()).as("exit code of%n%s", yaml.report()).isZero();
        synchronized (REPORT) {
            REPORT.append("<details><summary>").append(shell.name()).append(": <code>th-tool eval --format yaml")
                .append(" \"#{'os.name': cu.sys['os.name'], ... 'PATH': ...}\"</code></summary>\n\n```yaml\n")
                .append(yaml.out()).append(yaml.out().endsWith("\n") ? "" : "\n").append("```\n\n</details>\n\n");
        }
    }

    private static Path dir() throws IOException {
        return Files.createTempDirectory(root, "env-");
    }

    private static String firstLine(String text) {
        return text.lines().findFirst().orElse("");
    }

    /** {@code /etc/os-release} as a map, or empty where there is no such file */
    static Map<String, String> osRelease() throws IOException {
        Map<String, String> map = new LinkedHashMap<>();
        Path file = Path.of("/etc/os-release");
        if (!Shells.WINDOWS && Files.isRegularFile(file)) {
            for (String line : Files.readAllLines(file)) {
                int eq = line.indexOf('=');
                if (eq > 0) {
                    map.put(line.substring(0, eq), line.substring(eq + 1).replaceAll("^\"|\"$", ""));
                }
            }
        }
        return map;
    }
}
