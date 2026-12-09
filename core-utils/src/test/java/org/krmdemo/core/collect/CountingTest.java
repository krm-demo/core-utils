package org.krmdemo.core.collect;

import org.krmdemo.core.io.CuFiles;
import org.krmdemo.core.lang.ObjectProps;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.DumpUtils;

import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.SequencedMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.krmdemo.core.text.CuStrings.splitWords;
import static org.krmdemo.core.collect.Counting.countingMap;

/**
 * A unit-test to verify the utility-class {@link Counting}
 * <hr/>
 * This test loads the file outside the test classpath - so be careful when copy/paste it.
 */
public class CountingTest {

    String LICENSE_TEXT = CuFiles.loadFileAsText("src/test/resources/counting/mit-license.txt");

    @Test
    void testCountingMap() {
        Map<String, Integer> cntMapInt = countingMap(splitWords(LICENSE_TEXT));
        assertThat(cntMapInt).hasSize(117);
        assertThat(DumpUtils.dumpAsYamlTxt(cntMapInt))
            .isEqualTo(DumpUtils.dumpAsYamlTxt(cntMapInt));
    }

    @Test
    void testCountingSortedMap() {
    }

    @Test
    void testCountingLinkedMap() {
    }

    @Test
    void testCreationIsProhibited() {
        UnsupportedOperationException uoEx = assertThrows(UnsupportedOperationException.class,
            () -> ObjectProps.newInstance(Counting.class)
        );
        assertThat(uoEx.getMessage()).isEqualTo(
            "Cannot instantiate utility-class org.krmdemo.core.collect.Counting");
    }
}
