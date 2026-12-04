///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.dump.CuDump;
import org.krmdemo.core.sysinfo.CuSystemInfo;

/**
 * Prints a short report about this JVM and host as colored YAML.
 * <pre>
 *   jbang sysinfo@krm-demo/core-utils
 *   jbang sysinfo@krm-demo/core-utils --json
 * </pre>
 */
public class SysInfo {
    public static void main(String... args) {
        boolean json = args.length > 0 && args[0].equals("--json");
        (json ? CuDump.json(CuSystemInfo.current()) : CuDump.yaml(CuSystemInfo.current())).print(System.out);
    }
}
