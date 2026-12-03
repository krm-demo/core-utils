package org.krmdemo.core.lang;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Map;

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
            "Cannot instantiate utility-class org.krmdemo.core.lang.ObjectProps");
    }

    @Test
    void testPropValueChain() {
        Map<String, Object> root = Map.of("a", Map.of("b", Map.of("c", 42)), "text", "plain");
        assertThat(ObjectProps.propValue(root, "a", "b", "c")).isEqualTo(42);
        assertThat(ObjectProps.propValueStr(root, "a", "b", "c")).isEqualTo("42");
        assertThat(ObjectProps.propValue(root)).isSameAs(root);
        assertThat(ObjectProps.propValueStr(root, "a", "missing")).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> ObjectProps.propValue(root, "text", "x", "y"))
            .withMessage("Could not resolve the property-chain 'text.x.y' - the tail 'x.y' is unresolved "
                + "(the value of 'text' is expected to be a Map, but it's of type <<class java.lang.String>>).");
        assertThatIllegalArgumentException().isThrownBy(() -> ObjectProps.propValue(root, "a", "missing", "z"))
            .withMessageEndingWith("(the value of 'a.missing' is expected to be a Map, but it's null).");
    }

    @Test
    void testEqualPropsWithNulls() {
        assertThat(ObjectProps.equalProps(null, null, String::length)).isTrue();
        assertThat(ObjectProps.equalProps(null, "abc", String::length)).isFalse();
        assertThat(ObjectProps.equalProps("abc", "xyz", String::length)).isTrue();
    }
}
