///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.dump.Dump;
import org.krmdemo.core.sysinfo.SystemInfo;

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
        (json ? Dump.json(SystemInfo.current()) : Dump.yaml(SystemInfo.current())).print(System.out);
    }
}
