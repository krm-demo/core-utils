package org.krmdemo.core;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.StringBuilderOut;
import org.krmdemo.core.lang.ObjectProps;

import java.io.PrintStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * A unit-test to verify {@link CoreUtilsMain}
 */
public class CoreUtilsMainTest {

    @Test
    void testMainPrintsTheBuildInfo() {
        PrintStream original = System.out;
        StringBuilderOut out = StringBuilderOut.create();
        System.setOut(out);
        try {
            CoreUtilsMain.main();
        } finally {
            System.setOut(original);
        }
        assertThat(out.toString())
            .startsWith("This is a Main-class of 'core-utils' library")
            .contains("io.github.krm-demo:core-utils:");
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(CoreUtilsMain.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.CoreUtilsMain");
    }
}
