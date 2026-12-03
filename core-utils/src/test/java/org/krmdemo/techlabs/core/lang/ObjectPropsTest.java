package org.krmdemo.techlabs.core.lang;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatReflectiveOperationException;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A unit-test to verify the utility-class {@link ObjectProps}
 */
public class ObjectPropsTest {

    @Test
    void testNewInstance() {
        assertThat(ObjectProps.newInstance(String.class)).isEqualTo("");
        assertThatIllegalArgumentException().isThrownBy(
            () -> ObjectProps.newInstance(Integer.class)
        ).withCauseInstanceOf(NoSuchMethodException.class);
    }

    @Test
    void testCreationIsProhibited() {
        UnsupportedOperationException uoEx = assertThrows(UnsupportedOperationException.class,
            () -> ObjectProps.newInstance(ObjectProps.class)
        );
        assertThat(uoEx.getMessage()).isEqualTo(
            "Cannot instantiate utility-class org.krmdemo.techlabs.core.lang.ObjectProps");
    }
}
