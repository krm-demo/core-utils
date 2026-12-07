package org.krmdemo.thtool.cu;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.krmdemo.thtool.ThymeleafTool;
import org.krmdemo.thtool.helpers.CoreUtilsHelper;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link CuMemberAccess}: the same answers as Thymeleaf's own check, also when asked again.
 */
class CuMemberAccessTest {

    private final ThymeleafTool tt = new ThymeleafTool(CoreUtilsHelper::register);

    private String render(String expression) {
        return tt.processTemplateContent("[(${" + expression + "})]");
    }

    @Test
    void inFrontOfThymeleafsAccess() throws ReflectiveOperationException {
        Field field = Class.forName(CuMemberAccess.EVALUATOR).getDeclaredField(CuMemberAccess.FIELD);
        field.setAccessible(true);
        assertThat(field.get(null)).isInstanceOf(CuMemberAccess.class);
        assertThat(CuMemberAccess.install()).isTrue();  // the second time changes nothing
        assertThat(field.get(null)).isInstanceOf(CuMemberAccess.class)
            .extracting("thymeleaf").isNotInstanceOf(CuMemberAccess.class);
    }

    /** repeated: the second time the allowed calls come from the cache, and the forbidden ones still fail */
    @RepeatedTest(2)
    void allowedCallsStayAllowed() {
        assertThat(render("'ab,cd'.split(',').length + ' ' + 'abc'.toUpperCase()")).isEqualTo("2 ABC");
        assertThat(render("cu.List.of('xx', 'yy').size()")).isEqualTo("2");
        assertThat(render("cu.Math.max(3, 7)")).isEqualTo("7");
        assertThat(render("'abc'.getClass().getSimpleName()")).isEqualTo("String");
    }

    @RepeatedTest(2)
    void forbiddenCallsStayForbidden() {
        // a class loader and a static call are refused by Thymeleaf; the same expressions once more must fail again
        assertThatThrownBy(() -> render("'abc'.getClass().getClassLoader()")).hasStackTraceContaining("forbidden");
        assertThatThrownBy(() -> render("@java.util.Arrays@asList('ab')")).hasStackTraceContaining("forbidden");
    }
}
