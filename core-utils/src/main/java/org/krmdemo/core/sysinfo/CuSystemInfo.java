package org.krmdemo.core.sysinfo;

import java.net.InetAddress;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.Callable;

/**
 * A snapshot of the most useful facts about the running JVM and its host, taken with {@link #current()}.
 * Dumped with {@link org.krmdemo.core.dump.CuDump} it gives a short environment report for logs and bug reports;
 * {@code th-tool example runtime-info} renders it as a web page.
 * <p>
 * It holds no environment variables, JVM arguments or class path: those may carry secrets.
 *
 * @param hostName       the host name (or {@code "unknown"})
 * @param userName       the user that runs the JVM ({@code user.name})
 * @param osName         operating system ({@code os.name} and {@code os.arch})
 * @param osVersion      the version of the operating system ({@code os.version})
 * @param javaVersion    the full runtime version ({@link Runtime#version()})
 * @param javaVendor     the vendor of the runtime ({@code java.vendor})
 * @param vmName         the name of the virtual machine ({@code java.vm.name})
 * @param javaHome       the home directory of the runtime ({@code java.home}), {@code (native)} in a native binary
 *                       of GraalVM, which has no {@code java.home}
 * @param currentDir     the working directory ({@code user.dir})
 * @param tempDir        the temporary directory ({@code java.io.tmpdir})
 * @param pid            the id of this process
 * @param startTime      when this JVM started
 * @param uptime         how long this JVM runs, when the snapshot was taken
 * @param processors     number of available processors
 * @param maxMemoryMb    the maximum heap size in megabytes
 * @param totalMemoryMb  the heap size taken from the system now, in megabytes
 * @param freeMemoryMb   the free part of that heap, in megabytes
 * @param defaultCharset the default charset ({@link Charset#defaultCharset()})
 * @param timeZone       the default time zone
 * @param locale         the default locale
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public record CuSystemInfo(
    String hostName,
    String userName,
    String osName,
    String osVersion,
    String javaVersion,
    String javaVendor,
    String vmName,
    Path javaHome,
    Path currentDir,
    Path tempDir,
    long pid,
    Instant startTime,
    Duration uptime,
    int processors,
    long maxMemoryMb,
    long totalMemoryMb,
    long freeMemoryMb,
    String defaultCharset,
    String timeZone,
    String locale
) {

    private static final long MB = 1024 * 1024;

    /** {@link #javaHome()} of a native binary of GraalVM, which has no {@code java.home} */
    public static final String NATIVE_JAVA_HOME = "(native)";

    /**
     * @return the facts about this JVM and host at this moment
     */
    public static CuSystemInfo current() {
        Runtime runtime = Runtime.getRuntime();
        ProcessHandle self = ProcessHandle.current();
        Instant now = Instant.now();
        Instant startTime = self.info().startInstant().orElse(now);
        return new CuSystemInfo(
            resolveHostName(),
            System.getProperty("user.name"),
            System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")",
            System.getProperty("os.version"),
            Runtime.version().toString(),
            System.getProperty("java.vendor"),
            System.getProperty("java.vm.name"),
            Path.of(System.getProperty("java.home", NATIVE_JAVA_HOME)),
            Path.of(System.getProperty("user.dir")),
            Path.of(System.getProperty("java.io.tmpdir")),
            self.pid(),
            startTime,
            Duration.between(startTime, now),
            runtime.availableProcessors(),
            runtime.maxMemory() / MB,
            runtime.totalMemory() / MB,
            runtime.freeMemory() / MB,
            Charset.defaultCharset().name(),
            TimeZone.getDefault().getID(),
            Locale.getDefault().toLanguageTag()
        );
    }

    private static String resolveHostName() {
        return resolveHostName(System.getenv("HOSTNAME"), () -> InetAddress.getLocalHost().getHostName());
    }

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
