package org.krmdemo.core.sysinfo;

import java.net.InetAddress;
import java.nio.file.Path;
import java.util.concurrent.Callable;

/**
 * A snapshot of the most useful facts about the running JVM and its host, taken with {@link #current()}.
 * Dumped with {@link org.krmdemo.core.dump.CuDump} it gives a short environment report for logs and bug reports.
 *
 * @param hostName      the host name (or {@code "unknown"})
 * @param userName      the user that runs the JVM ({@code user.name})
 * @param osName        operating system ({@code os.name} and {@code os.arch})
 * @param javaVersion   the full runtime version ({@link Runtime#version()})
 * @param javaVendor    the vendor of the runtime ({@code java.vendor})
 * @param javaHome      the home directory of the runtime ({@code java.home})
 * @param currentDir    the working directory ({@code user.dir})
 * @param tempDir       the temporary directory ({@code java.io.tmpdir})
 * @param processors    number of available processors
 * @param maxMemoryMb   the maximum heap size in megabytes
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record CuSystemInfo(
    String hostName,
    String userName,
    String osName,
    String javaVersion,
    String javaVendor,
    Path javaHome,
    Path currentDir,
    Path tempDir,
    int processors,
    long maxMemoryMb
) {

    /**
     * @return the facts about the current JVM and host
     */
    public static CuSystemInfo current() {
        return new CuSystemInfo(
            resolveHostName(),
            System.getProperty("user.name"),
            System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")",
            Runtime.version().toString(),
            System.getProperty("java.vendor"),
            Path.of(System.getProperty("java.home")),
            Path.of(System.getProperty("user.dir")),
            Path.of(System.getProperty("java.io.tmpdir")),
            Runtime.getRuntime().availableProcessors(),
            Runtime.getRuntime().maxMemory() / (1024 * 1024)
        );
    }

    private static String resolveHostName() {
        return resolveHostName(System.getenv("HOSTNAME"), () -> InetAddress.getLocalHost().getHostName());
    }

    /**
     * @param fromEnv the value of the {@code HOSTNAME} environment variable (or {@code null})
     * @param lookup the name of the local host from the network settings
     * @return {@code fromEnv} if it is not blank, otherwise the result of {@code lookup}, or {@code "unknown"} if it fails
     */
    static String resolveHostName(String fromEnv, Callable<String> lookup) {
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv;
        }
        try {
            return lookup.call();
        } catch (Exception ex) {
            return "unknown";
        }
    }
}
