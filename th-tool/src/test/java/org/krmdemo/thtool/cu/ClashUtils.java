package org.krmdemo.thtool.cu;

/**
 * Not annotated: added explicitly, like {@code --cu clash=org.krmdemo.thtool.cu.ClashUtils}.
 */
public final class ClashUtils {

    private ClashUtils() {
    }

    public static String greet(String name) {
        return "Hi " + name;
    }
}
