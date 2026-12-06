package org.krmdemo.core.sysinfo;

import org.junit.jupiter.api.Test;

import java.net.UnknownHostException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A unit-test to verify {@link CuSystemInfo}
 */
public class CuSystemInfoTest {

    @Test
    void testCurrent() {
        CuSystemInfo info = CuSystemInfo.current();
        assertThat(info.hostName()).isNotBlank();
        assertThat(info.userName()).isEqualTo(System.getProperty("user.name"));
        assertThat(info.osName()).startsWith(System.getProperty("os.name")).endsWith("(" + System.getProperty("os.arch") + ")");
        assertThat(info.javaVersion()).isEqualTo(Runtime.version().toString());
        assertThat(info.javaVendor()).isEqualTo(System.getProperty("java.vendor"));
        assertThat(info.javaHome()).isEqualTo(Path.of(System.getProperty("java.home", CuSystemInfo.NATIVE_JAVA_HOME)));
        assertThat(info.currentDir()).isEqualTo(Path.of(System.getProperty("user.dir")));
        assertThat(info.tempDir()).isEqualTo(Path.of(System.getProperty("java.io.tmpdir")));
        assertThat(info.osVersion()).isEqualTo(System.getProperty("os.version"));
        assertThat(info.vmName()).isEqualTo(System.getProperty("java.vm.name"));
        assertThat(info.pid()).isEqualTo(ProcessHandle.current().pid());
        assertThat(info.startTime()).isBefore(java.time.Instant.now());
        assertThat(info.uptime()).isPositive();
        assertThat(info.processors()).isPositive();
        assertThat(info.maxMemoryMb()).isPositive();
        assertThat(info.totalMemoryMb()).isPositive().isLessThanOrEqualTo(info.maxMemoryMb());
        assertThat(info.freeMemoryMb()).isNotNegative().isLessThanOrEqualTo(info.totalMemoryMb());
        assertThat(info.defaultCharset()).isEqualTo(java.nio.charset.Charset.defaultCharset().name());
        assertThat(info.timeZone()).isEqualTo(java.util.TimeZone.getDefault().getID());
        assertThat(info.locale()).isEqualTo(java.util.Locale.getDefault().toLanguageTag());
    }

    @Test
    void testHostName() {
        assertThat(CuSystemInfo.resolveHostName("from-env", () -> "from-lookup")).isEqualTo("from-env");
        assertThat(CuSystemInfo.resolveHostName(null, () -> "from-lookup")).isEqualTo("from-lookup");
        assertThat(CuSystemInfo.resolveHostName("  ", () -> "from-lookup")).isEqualTo("from-lookup");
        assertThat(CuSystemInfo.resolveHostName(null, () -> { throw new UnknownHostException("offline"); }))
            .isEqualTo("unknown");
    }
}
