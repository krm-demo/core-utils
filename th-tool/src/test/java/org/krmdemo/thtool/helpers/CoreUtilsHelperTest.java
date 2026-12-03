package org.krmdemo.thtool.helpers;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.time.CoreDateTimeUtils;
import org.krmdemo.core.time.DateTimeParts;
import org.krmdemo.core.dump.DumpUtils;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

/**
 * A unit-test for <b>{@code th-tool}</b>-helper {@link CoreUtilsHelper}.
 * <hr/>
 * Here is a good example of mocking the static-methods, which is one of the latest feature of <b>mockito</b>-library.
 *
 * @see <a href="https://www.javadoc.io/static/org.mockito/mockito-core/5.20.0/org.mockito/org/mockito/Mockito.html#48">
 *     (Mockito JavaDoc) 48. Mocking static methods
 * </a>
 * @see <a href="https://www.baeldung.com/mockito-mock-static-methods">
 *     (Baeldung) Mocking Static Methods With <code>Mockito</code>
 * </a>
 */
public class CoreUtilsHelperTest {

    private final CoreUtilsHelper cu = new CoreUtilsHelper();

    @Test
    void testDelegationTo_DumpUtils() {
        try (MockedStatic<DumpUtils> mockedDumpUtils = mockStatic(DumpUtils.class)) {
            // register mocking expectations:
            mockedDumpUtils.when(() -> DumpUtils.dumpAsJsonTxt(any()))
                .thenReturn("some-result for 'dumpAsJsonTxt(Object)'");
            mockedDumpUtils.when(() -> DumpUtils.dumpAsYamlTxt(any()))
                .thenReturn("some-result for 'dumpAsYamlTxt(Object)'");
            // perform the invocation of our helper and assert the expected delegations:
            assertThat(cu.dumpAsJsonTxt(List.of(1, 2, 3)))
                .isEqualTo("some-result for 'dumpAsJsonTxt(Object)'");
            assertThat(cu.dumpAsYamlTxt(List.of(1, 2, 3)))
                .isEqualTo("some-result for 'dumpAsYamlTxt(Object)'");
        }
    }

    @Test
    void testDumpForTemplates() {
        assertThat(cu.json(List.of(1, 2)).text()).isEqualTo("[\n  1,\n  2\n]");
        assertThat(cu.yaml(java.util.Map.of("a", 1)).theme(cu.getDark()).html()).contains("#0d1117");
    }

    @Test
    void testDelegationTo_DateTimeUtils() {
        DateTimeParts partsNow = DateTimeParts.now(); // <-- there could be any predefined value to assert
        try (MockedStatic<CoreDateTimeUtils> mockedDumpUtils = mockStatic(CoreDateTimeUtils.class)) {
            // register mocking expectations:
            mockedDumpUtils.when(() -> CoreDateTimeUtils.parseIsoInstant(anyString())).thenReturn(partsNow);
            // perform the invocation of our helper and assert the expected delegations:
            assertThat(cu.dateTimeParts("2007-12-03T10:15:30.00Z")).isEqualTo(partsNow);
        }
    }
}
