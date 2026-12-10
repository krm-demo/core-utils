package org.krmdemo.core;

import org.krmdemo.core.buildinfo.CuBuildInfo;
import org.krmdemo.core.buildinfo.CoreUtilsBuildInfo;

/**
 * A small entry point that prints the build information of core-utils ({@link CoreUtilsBuildInfo}): which version
 * and commit a jar on the classpath is.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public class CoreUtilsMain {

    /**
     * JVM entry-point
     *
     * @param args unused command-line arguments
     */
    public static void main(String... args) {
        System.out.println("This is a Main-class of 'core-utils' library (just a test message here)");
        CuBuildInfo buildInfo = CoreUtilsBuildInfo.getInstance();
        System.out.println(buildInfo);
    }

    private CoreUtilsMain() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
