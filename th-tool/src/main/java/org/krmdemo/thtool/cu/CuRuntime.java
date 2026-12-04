package org.krmdemo.thtool.cu;

import lombok.Getter;
import org.krmdemo.core.sysinfo.CuSystemInfo;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.Instant;

import static org.krmdemo.core.dump.DumpUtils.dumpAsYamlTxt;

/**
 * Information about the running th-tool process, available in templates as {@code ${cu.rt}}:
 * {@code ${cu.rt.javaVersion}}, {@code ${cu.rt.hostName}}, {@code ${cu.rt.ci}}, ...
 * <p>
 * A class with getters (not a record), so Thymeleaf's fast property path and Jackson both see the properties.
 */
@Getter
public final class CuRuntime {

    private final String hostName;
    private final String userName;
    private final String osName;
    private final String javaVersion;
    private final String javaVendor;
    private final String javaHome;
    private final String currentDir;
    private final String tempDir;
    private final int processors;
    private final long maxMemoryMb;
    private final long usedMemoryMb;
    private final long pid;
    private final Instant startedAt;
    private final Duration uptime;
    /** {@code true} on any CI server that sets {@code CI=true} (GitHub Actions, GitLab, ...) */
    private final boolean ci;
    /** {@code true} inside GitHub Actions */
    private final boolean githubActions;

    /**
     * @return the runtime of the current process
     */
    public static CuRuntime current() {
        return new CuRuntime();
    }

    private CuRuntime() {
        CuSystemInfo sys = CuSystemInfo.current();
        Runtime rt = Runtime.getRuntime();
        this.hostName = sys.hostName();
        this.userName = sys.userName();
        this.osName = sys.osName();
        this.javaVersion = sys.javaVersion();
        this.javaVendor = sys.javaVendor();
        this.javaHome = sys.javaHome().toString();
        this.currentDir = sys.currentDir().toString();
        this.tempDir = sys.tempDir().toString();
        this.processors = sys.processors();
        this.maxMemoryMb = sys.maxMemoryMb();
        this.usedMemoryMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        this.pid = ProcessHandle.current().pid();
        this.startedAt = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
        this.uptime = Duration.ofMillis(ManagementFactory.getRuntimeMXBean().getUptime());
        this.ci = "true".equalsIgnoreCase(System.getenv("CI"));
        this.githubActions = "true".equalsIgnoreCase(System.getenv("GITHUB_ACTIONS"));
    }

    @Override
    public String toString() {
        return dumpAsYamlTxt(this);
    }
}
