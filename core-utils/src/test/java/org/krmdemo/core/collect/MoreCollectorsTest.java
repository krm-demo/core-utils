package org.krmdemo.core.collect;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.SequencedMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.krmdemo.core.collect.MoreStreams.nameValue;

/**
 * A unit-test to verify the utility-class {@link MoreCollectors}.
 * <hr/>
 * The reversing collectors are checked with parallel streams too: there the parts of a stream are collected
 * separately and then combined, and the combined result must still be the whole stream in reverse order.
 */
public class MoreCollectorsTest {

    private static final int SIZE = 10_000;  // big enough to be split into several parts by a parallel stream

    private static Stream<Integer> numbers(boolean parallel) {
        Stream<Integer> numbers = IntStream.range(0, SIZE).boxed();
        return parallel ? numbers.parallel() : numbers;
    }

    private static List<Integer> numbersReversed() {
        return IntStream.range(0, SIZE).map(i -> SIZE - 1 - i).boxed().toList();
    }

    @ParameterizedTest(name = "parallel = {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("toListReversed(): the elements in reverse order, also from a parallel stream")
    void testToListReversed(boolean parallel) {
        ArrayList<Integer> reversed = numbers(parallel).collect(MoreCollectors.toListReversed());
        assertThat(reversed).isInstanceOf(ArrayList.class).containsExactlyElementsOf(numbersReversed());
    }

    @ParameterizedTest(name = "parallel = {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("toLinkedListReversed(): the elements in reverse order, also from a parallel stream")
    void testToLinkedListReversed(boolean parallel) {
        LinkedList<Integer> reversed = numbers(parallel).collect(MoreCollectors.toLinkedListReversed());
        assertThat(reversed).containsExactlyElementsOf(numbersReversed());
    }

    @ParameterizedTest(name = "parallel = {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("toDequeReversed(): the elements in reverse order, also from a parallel stream")
    void testToDequeReversed(boolean parallel) {
        Deque<Integer> reversed = numbers(parallel).collect(MoreCollectors.toDequeReversed());
        assertThat(reversed).isInstanceOf(ArrayDeque.class).containsExactlyElementsOf(numbersReversed());
    }

    @Test
    @DisplayName("toLinkedList() and toDeque(): the elements in their order")
    void testToLinkedListAndDeque() {
        assertThat(Stream.of("a", "b", "c").collect(MoreCollectors.toLinkedList()))
            .isInstanceOf(LinkedList.class).containsExactly("a", "b", "c");
        Deque<String> deque = Stream.of("a", "b", "c").collect(MoreCollectors.toDeque());
        assertThat(deque).isInstanceOf(ArrayDeque.class).containsExactly("a", "b", "c");
        assertThat(deque.peekFirst()).isEqualTo("a");
    }

    @Test
    @DisplayName("toSortedSet(comparator): sorted by the comparator, which must not be null")
    void testToSortedSetWithComparator() {
        NavigableSet<String> byLength = Stream.of("ccc", "a", "bb", "dd")
            .collect(MoreCollectors.toSortedSet(Comparator.comparing(String::length)));
        assertThat(byLength).containsExactly("a", "bb", "ccc");  // "dd" has the length of "bb": a duplicate
        assertThatNullPointerException().isThrownBy(
            () -> Stream.of("a").collect(MoreCollectors.toSortedSet(null)));
    }

    @Test
    @DisplayName("toSortedMap() and toLinkedMap() collect entries; later duplicates overwrite earlier ones")
    void testEntriesToMaps() {
        List<Map.Entry<String, Integer>> entries = List.of(
            nameValue("two", 2), nameValue("one", 1), nameValue("three", 3), nameValue("one", 11));
        NavigableMap<String, Integer> sorted = entries.stream().collect(MoreCollectors.toSortedMap());
        assertThat(sorted.keySet()).containsExactly("one", "three", "two");
        assertThat(sorted).containsEntry("one", 11);
        SequencedMap<String, Integer> linked = entries.stream().collect(MoreCollectors.toLinkedMap());
        assertThat(linked.keySet()).containsExactly("two", "one", "three");
        assertThat(linked).containsEntry("one", 11);
    }
}
