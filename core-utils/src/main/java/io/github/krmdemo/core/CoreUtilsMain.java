package io.github.krmdemo.core;

import io.github.krmdemo.core.buildinfo.BuildInfo;
import io.github.krmdemo.core.buildinfo.CoreUtilsBuildInfo;

/**
 * TODO: provide the comprehensive Java-Doc !!!
 */
public class CoreUtilsMain {

    /**
     * JVM entry-point
     *
     * @param args unused command-line arguments
     */
    public static void main(String... args) {
        System.out.println("This is a Main-class of 'core-utils' library (just a test message here)");
        BuildInfo buildInfo = CoreUtilsBuildInfo.getInstance();
        System.out.println(buildInfo);
    }
}
