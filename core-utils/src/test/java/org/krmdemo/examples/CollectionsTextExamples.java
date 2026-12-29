package org.krmdemo.examples;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.collect.CuCollectors;
import org.krmdemo.core.collect.CuStreams;
import org.krmdemo.core.text.CuBanner;
import org.krmdemo.core.text.CuStrings;

import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.SequencedSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Collections and text: {@code skills/core-utils/references/collections-text.md} */
class CollectionsTextExamples extends SkillExample {

    @Test
    void collectors() {
        // region collectors
        SequencedSet<String> firstSeen = Stream.of("b", "a", "b", "c").collect(CuCollectors.toLinkedSet());
        NavigableMap<String, Integer> sorted = Map.of("b", 2, "a", 1).entrySet().stream()
            .collect(CuCollectors.toSortedMap());                       // a TreeMap from entries
        List<Integer> reversed = CuStreams.reversedList(1, 2, 3);
        System.out.println(firstSeen + " " + sorted + " " + reversed);
        // endregion
        assertThat(out()).isEqualTo("[b, a, c] {a=1, b=2} [3, 2, 1]\n");
    }

    @Test
    void text() {
        // region text
        List<String> words = CuStrings.splitWordsList("  one two\tthree ");
        String lines = Stream.of("a", "b").collect(CuStrings.multiLine());   // joined with new lines
        System.out.println(words + " " + lines.lines().count());
        // endregion
        assertThat(out()).isEqualTo("[one, two, three] 2\n");
    }

    @Test
    void banner() {
        // region banner
        String banner = CuBanner.banner("Hi").toString();   // big letters (FIGlet fonts), for a terminal
        // endregion
        assertThat(banner.lines().count()).isGreaterThan(2);
    }
}
