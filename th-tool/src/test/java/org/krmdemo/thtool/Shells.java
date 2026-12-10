package org.krmdemo.thtool;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shells of this machine that the integration tests run commands in, the way a user types them:
 * <ul>
 *     <li>{@code bash}: on Windows the one of Git for Windows (not {@code C:\Windows\System32\bash.exe} of WSL,
 *     which Windows would find first); {@code TH_TOOL_BASH} overrides it;</li>
 *     <li>{@code zsh}, when there is one ({@code /bin/zsh}, {@code /usr/bin/zsh});</li>
 *     <li>{@code cmd.exe} on Windows, for {@link #cmd()} only: its quoting differs from the POSIX shells.</li>
 * </ul>
 * In every command {@code th-tool} is a small launcher in {@code .bin} of the working directory, put first in
 * {@code PATH}: the launcher of {@code ./gradlew :th-tool:installDist} (system property {@code th-tool.bin}),
 * or the command of {@code -Pth-tool.cmd}, like {@code jbang io.github.krm-demo:th-tool:21.32.1}.
 */
final class Shells {

    static final boolean WINDOWS = File.separatorChar == '\\';

    /** a shell: its name and how to give it a command */
    record Shell(String name, List<String> prefix) {
        boolean isCmd() {
            return "cmd".equals(name);
        }
    }

    /**
     * What a command did. Both outputs are read as UTF-8, and Windows line ends ({@code \r\n}) are turned into
     * {@code \n}: the checks are the same on every system, and a wrong encoding still shows.
     */
    record Result(String command, Shell shell, int exitCode, String out, String err) {
        String report() {
            return String.format("%s: %s%n--- exit code %d, stdout ---%n%s--- stderr ---%n%s",
                shell.name(), command, exitCode, out, err);
        }

        /**
         * the standard error without the progress lines of JBang and the notes of the JVM about its options
         * ("Picked up JAVA_TOOL_OPTIONS: ..."), which a corporate laptop often sets for its proxy and truststore
         */
        List<String> errLines() {
            return err.lines().filter(line -> !line.startsWith("[jbang]") && !line.startsWith("Picked up ")).toList();
        }
    }

    private Shells() {
    }

    /**
     * @return bash, and zsh when it is there
     */
    static List<Shell> posix() {
        List<Shell> shells = new ArrayList<>();
        shells.add(new Shell("bash", List.of(bash())));
        for (String zsh : List.of("/bin/zsh", "/usr/bin/zsh")) {
            if (!WINDOWS && new File(zsh).canExecute()) {
                shells.add(new Shell("zsh", List.of(zsh)));
                break;
            }
        }
        return shells;
    }

    /**
     * @return {@code cmd.exe} on Windows, nothing elsewhere
     */
    static List<Shell> cmd() {
        return WINDOWS ? List.of(new Shell("cmd", List.of("cmd.exe", "/d", "/c"))) : List.of();
    }

    private static String bash() {
        String bash = System.getenv("TH_TOOL_BASH");
        if (bash != null && !bash.isBlank()) {
            return bash;
        }
        if (WINDOWS) {
            for (String dir : List.of(System.getenv("ProgramFiles"), "C:\\Program Files")) {
                if (dir != null && new File(dir, "Git\\bin\\bash.exe").canExecute()) {
                    return new File(dir, "Git\\bin\\bash.exe").getPath();
                }
            }
        }
        return "bash";
    }

    /**
     * @return what stands for {@code th-tool} in the launchers: the command of {@code -Pth-tool.cmd}, or empty
     */
    static String thToolCommand() {
        return System.getProperty("th-tool.cmd", "").strip();
    }

    /**
     * Writes the launchers {@code th-tool} (POSIX shells) and {@code th-tool.cmd} (cmd.exe) into {@code dir/.bin}.
     *
     * @param dir a working directory
     * @return the directory {@code .bin}
     */
    static Path bin(Path dir) throws IOException {
        Path bin = Files.createDirectories(dir.resolve(".bin"));
        String cmd = thToolCommand();
        Path installed = Path.of(System.getProperty("th-tool.bin", "build/install/th-tool/bin")).toAbsolutePath();
        String posix = cmd.isEmpty() ? "'" + installed.resolve("th-tool").toString().replace('\\', '/') + "'" : cmd;
        Path sh = bin.resolve("th-tool");
        Files.writeString(sh, "#!/bin/sh\nexec " + posix + " \"$@\"\n");
        assertThat(sh.toFile().setExecutable(true)).isTrue();
        if (WINDOWS) {
            String bat = cmd.isEmpty() ? "\"" + installed.resolve("th-tool.bat") + "\"" : cmd;
            // no "call": it doubles every ^ of the arguments, even in quotes; the last line hands over anyway
            Files.writeString(bin.resolve("th-tool.cmd"), "@" + bat + " %*\r\n");
        }
        return bin;
    }

    /**
     * Runs a command in a shell, in a directory with the launchers of {@link #bin(Path)}.
     *
     * @param shell   the shell
     * @param command the command, as a user types it
     * @param dir     the working directory
     * @return what it did
     */
    static Result run(Shell shell, String command, Path dir) throws IOException, InterruptedException {
        Path bin = bin(dir);
        List<String> args = new ArrayList<>(shell.prefix());
        if (shell.isCmd()) {
            // as typed at the prompt: from a .cmd file, untouched by the quoting of Java's arguments on Windows
            Path script = dir.resolve(".command.cmd");
            Files.writeString(script, "@echo off\r\n" + command + "\r\n");
            args.add(script.toString());
        } else {
            // from a file, as typed: on Windows Java would drop the " inside the argument of bash -c
            Files.writeString(dir.resolve(".command.sh"), command + "\n");
            args.add(".command.sh");
        }
        Path out = dir.resolve(".out");
        Path err = dir.resolve(".err");
        ProcessBuilder pb = new ProcessBuilder(args).directory(dir.toFile())
            .redirectOutput(out.toFile()).redirectError(err.toFile()).redirectInput(ProcessBuilder.Redirect.from(nul()));
        Map<String, String> env = pb.environment();
        String pathName = env.keySet().stream().filter("PATH"::equalsIgnoreCase).findFirst().orElse("PATH");
        env.put(pathName, bin + File.pathSeparator + env.getOrDefault(pathName, ""));
        env.put("TH_TOOL_LOG_DIR", dir.resolve(".logs").toString());
        env.put("JBANG_NO_VERSION_CHECK", "1");
        env.remove("NO_COLOR");
        Process process = pb.start();
        if (!process.waitFor(5, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            throw new AssertionError(shell.name() + ": " + command + " - no end after 5 minutes");
        }
        return new Result(command, shell, process.exitValue(), read(out), read(err));
    }

    private static File nul() {
        return new File(WINDOWS ? "NUL" : "/dev/null");
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
