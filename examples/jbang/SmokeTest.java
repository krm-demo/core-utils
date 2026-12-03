///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.buildinfo.CoreUtilsBuildInfo;
import org.krmdemo.core.collect.CuCollectors;
import org.krmdemo.core.dump.CuDump;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Checks a published core-utils the way a user gets it: from a Maven repository, through JBang.
 * The release workflows run it right after publishing; it exits with 1 when something is wrong.
 * <pre>
 *   jbang -Dcu.version=21.30.2 examples/jbang/SmokeTest.java
 * </pre>
 */
public class SmokeTest {
    static int failures = 0;

    static void check(String what, Object actual, Object expected) {
        boolean ok = expected.equals(actual);
        System.out.printf("%s %s%n", ok ? "ok  " : "FAIL", what);
        if (!ok) {
            System.out.printf("     expected: %s%n     actual:   %s%n", expected, actual);
            failures++;
        }
    }

    public static void main(String... args) {
        var info = CoreUtilsBuildInfo.getInstance();
        String expectedVersion = System.getProperty("cu.version");
        if (expectedVersion != null && !expectedVersion.equals("RELEASE")) {
            check("build info has the requested version", info.getProjectVersion(), expectedVersion);
        }
        check("build info loads without errors", info.getLoadingErrors(), List.of());
        check("JSON keeps types", CuDump.json(Map.of("n", 1)).text(), "{\n  \"n\": 1\n}");
        check("YAML quotes what would be misread", CuDump.yaml(Map.of("k", "yes")).text(), "k: \"yes\"");
        check("HTML is escaped", CuDump.json("<b>").html().contains("&lt;b&gt;"), true);
        check("sorted set collector", Stream.of("b", "a").collect(CuCollectors.toSortedSet()).first(), "a");
        System.out.println(failures == 0 ? "core-utils " + info.getProjectVersion() + ": all checks passed" : failures + " check(s) failed");
        System.exit(failures == 0 ? 0 : 1);
    }
}
