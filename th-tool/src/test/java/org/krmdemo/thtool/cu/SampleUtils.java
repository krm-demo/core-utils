package org.krmdemo.thtool.cu;

import org.krmdemo.cu.CuUtility;

import java.util.List;

/**
 * A user's utility class as a th-tool user would write it: the annotation processor of the test sources
 * ({@code testAnnotationProcessor} in Gradle) indexes it, and {@code cu} finds it with no configuration.
 */
@CuUtility("sample")
public final class SampleUtils {

    private SampleUtils() {
    }

    public static String greet(String name) {
        return "Hello, " + name + "!";
    }

    public static String greet(String name, int times) {
        return String.join(" ", java.util.Collections.nCopies(times, greet(name)));
    }

    public static String join(String... parts) {
        return String.join("+", parts);
    }

    public static long square(long x) {
        return x * x;
    }

    public static int getAnswer() {
        return 42;
    }

    public static List<String> splitWordsList(String ignored) {
        return List.of("shadowed by MoreStrings in the flat namespace");
    }
}
