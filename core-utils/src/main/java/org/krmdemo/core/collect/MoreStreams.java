package org.krmdemo.core.collect;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.SequencedMap;
import java.util.SequencedSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.krmdemo.core.collect.MoreCollectors.toLinkedListReversed;
import static org.krmdemo.core.collect.MoreCollectors.toLinkedMap;
import static org.krmdemo.core.collect.MoreCollectors.toLinkedSet;
import static org.krmdemo.core.collect.MoreCollectors.toListReversed;
import static org.krmdemo.core.collect.MoreCollectors.toSortedMap;
import static org.krmdemo.core.collect.MoreCollectors.toSortedSet;

/**
 * Utility-class that provides methods to transform the stream or var-args-arrays of values into linked or sorted sets
 * and stream or var-args-arrays of {@link Map.Entry entries} into linked or sorted map.
 * An enumeration {@link MergeFunction} could be used to handle the entries with the same {@link Map.Entry#getKey() key}.
 * <hr/>
 * Some miscellaneous helper utility-methods to work with primitive streams are also added...
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public class MoreStreams {

    // ===========================================================================================
    //            Utility-methods to convert IntStreams to List<Integer>
    // ===========================================================================================

    /**
     * @param intsArr array of primitive {@code int}s
     * @return a {@link List} of {@link Integer}
     */
    public static List<Integer> intsList(int... intsArr) {
        return intsList(IntStream.of(intsArr));
    }

    /**
     * @param ints stream of primitive {@code int}s
     * @return a {@link List} of {@link Integer}
     */
    public static List<Integer> intsList(IntStream ints) {
        return ints.boxed().toList();
    }

    /**
     * @param startInclusive the lower bound of the range (inclusive)
     * @param endExclusive the higher bound of the range (exclusive)
     * @return the {@link List} of all {@link Integer} in the range {@code [ startInclusive ; endExclusive )}
     */
    public static List<Integer> intsListRange(int startInclusive, int endExclusive) {
        return intsList(IntStream.range(startInclusive, endExclusive));
    }

    /**
     * @param startInclusive the lower bound of the range (inclusive)
     * @param endInclusive the higher bound of the range (inclusive)
     * @return the {@link List} of all {@link Integer} in the range {@code [ startInclusive ; endInclusive ]}
     */
    public static List<Integer> intsListRangeClosed(int startInclusive, int endInclusive) {
        return intsList(IntStream.rangeClosed(startInclusive, endInclusive));
    }

    /**
     * Un-boxing the stream of {@link Integer}s
     *
     * @param integers the stream of {@link Integer}s to un-box
     * @return the stream of primitive {@code int}s
     */
    public static IntStream intStream(Stream<Integer> integers) {
        return integers.mapToInt(Integer::intValue);
    }

    /**
     * @param integersList a {@link List} of {@link Integer}
     * @return the stream of primitive {@code int}s
     */
    public static IntStream intStream(List<Integer> integersList) {
        return intStream(integersList.stream());
    }

    // ===========================================================================================
    //        Utility-methods to create a reverse streams from the given array or list
    // ===========================================================================================

    public static IntStream reversed(int... valuesArr) {
        return IntStream.rangeClosed(1, valuesArr.length).map(i -> valuesArr[valuesArr.length - i]);
    }
    public static IntStream reversed(List<Integer> valuesList) {
        return IntStream.rangeClosed(1, valuesList.size()).map(i -> valuesList.get(valuesList.size() - i));
    }

    public static int[] reversedArr(int... valuesArr) {
        return reversed(valuesArr).toArray();
    }
    public static int[] reversedArr(java.util.stream.IntStream values) {
        return reversedArr(values.toArray());
    }

    public static ArrayList<Integer> reversedList(int... valuesArr) {
        return reversedList(Arrays.stream(valuesArr).boxed());
    }
    public static ArrayList<Integer> reversedList(IntStream values) {
        return reversedList(values.boxed());
    }
    public static <T> ArrayList<T> reversedList(Stream<T> boxedStream) {
        return boxedStream.collect(toListReversed());
    }
    public static <T> ArrayList<T> reversedList(List<T> valuesList) {
        return reversedList(valuesList.stream());
    }

    public static LinkedList<Integer> reversedLinkedList(int... valuesArr) {
        return reversedLinkedList(Arrays.stream(valuesArr).boxed());
    }
    public static LinkedList<Integer> reversedLinkedList(IntStream values) {
        return reversedLinkedList(values.boxed());
    }
    public static <T> LinkedList<T> reversedLinkedList(Stream<T> boxedStream) {
        return boxedStream.collect(toLinkedListReversed());
    }
    public static <T> LinkedList<T> reversedLinkedList(List<T> valuesList) {
        return reversedLinkedList(valuesList.stream());
    }

    // --------------------------------------------------------------------------------------------

    /**
     * Getting the {@link Stream} of elements in passed {@link Iterable}.
     * <hr/>
     * <u><i>Note:</i></u> the returned stream could be used only once, but the construction is very chip
     * from performance and memory foot-print point of view - so, there's no problem to invoke this method multiple times.
     *
     * @param elems elements to get the {@link Stream} of
     * @return a sequential {@link Stream} of elements in {@code elems}
     * @param <T> a type of elements in {@code elems}
     */
    public static <T> Stream<T> streamOf(Iterable<T> elems) {
        return StreamSupport.stream(elems.spliterator(), false);
    }

    /**
     * This method returns the {@link List}, which appears to be two whole copies of {@code elems}.
     * The order of elements in the first and the second copy remains exactly the same as in original {@link Iterable}.
     *
     * @param elems elements to <i>multiply twice</i>
     * @return the {@link List}, which appears to be two whole copy of {@code elems}
     * @param <T> a type of elements in {@code elems}
     */
    public static <T> List<T> listTwiceOf(Iterable<T> elems) {
        return Stream.concat(streamOf(elems), streamOf(elems)).toList();
    }

    // --------------------------------------------------------------------------------------------

    /**
     * @param valuesArr var-args-arrays of values
     * @return the sorted set of those values as {@link NavigableSet}
     * @param <T> the type of value that must implement {@link Comparable}
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T extends Comparable<T>> NavigableSet<T> sortedSet(T... valuesArr) {
        return sortedSet(Arrays.stream(valuesArr));
    }

    /**
     * @param values stream of values
     * @return the sorted set of those values as {@link NavigableSet}
     * @param <T> the type of value that must implement {@link Comparable}
     */
    public static <T extends Comparable<T>> NavigableSet<T> sortedSet(Stream<T> values) {
        return values.collect(toSortedSet());
    }

    /**
     * @param valuesIter collection of values as {@link Iterable}
     * @return the sorted set of those values as {@link NavigableSet}
     * @param <T> the type of elements that must implement {@link Comparable}
     */
    public static <T extends Comparable<T>> NavigableSet<T> sortedSet(Iterable<T> valuesIter) {
        return sortedSet(StreamSupport.stream(valuesIter.spliterator(), false));
    }

    /**
     * @param valuesArr var-args-arrays of values
     * @return the linked set of those values as {@link SequencedSet}
     * @param <T> the type of elements
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> SequencedSet<T> linkedSet(T... valuesArr) {
        return linkedSet(Arrays.stream(valuesArr));
    }

    /**
     * @param values stream of values
     * @return the linked set of those values as {@link SequencedSet}
     * @param <T> the type of elements
     */
    public static <T> SequencedSet<T> linkedSet(Stream<T> values) {
        return values.collect(toLinkedSet());
    }

    /**
     * @param valuesIter collection of values as {@link Iterable}
     * @return the linked set of those values as {@link SequencedSet}
     * @param <T> the type of elements
     */
    public static <T> SequencedSet<T> linkedSet(Iterable<T> valuesIter) {
        return linkedSet(StreamSupport.stream(valuesIter.spliterator(), false));
    }

    /**
     * A factory-method to produce an instance of {@link Map.Entry} from {@code key} and {@code value}.
     *
     * @param key a key of entry to create
     * @param value a value of entry to create
     * @return an instance of {@link Map.Entry} as {@link AbstractMap.SimpleEntry}
     * @param <K> the type of key
     * @param <V> the type of value
     */
    public static <K, V> Map.Entry<K, V> keyValue(K key, V value) {
        return new AbstractMap.SimpleEntry<>(key, value);
    }

    /**
     * The same as {@link #keyValue(Object, Object) keyValue(K key, V value)},
     * but when the type of {@code key} is {@link String} (we can call such {@code key} as {@code name} in this case).
     *
     * @param name a name of entry to create
     * @param value a value of entry to create
     * @return an instance of {@link Map.Entry} as {@link AbstractMap.SimpleEntry}
     * @param <V> the type of value
     */
    public static <V> Map.Entry<String, V> nameValue(String name, V value) {
        return keyValue(name, value);
    }

    /**
     * Transform the var-args-arrays of entries into the sorted map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the default merge-function {@link MergeFunction#OVERWRITE}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param entriesArr var-args-arrays of entries
     * @return the sorted map, which is collected from those entries, as {@link NavigableMap},
     * @param <K> the type of key that must implement {@link Comparable}
     * @param <V> the type of value
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <K extends Comparable<K>, V> NavigableMap<K, V>
    sortedMap(Map.Entry<K,V>... entriesArr) {
        return sortedMap(Arrays.stream(entriesArr).filter(MoreStreams::entryIsValid));
    }

    /**
     * Transform the var-args-arrays of entries into the sorted map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the passed {@code mergeFunction}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param mergeFunction the merge-function to handle the entries with the same {@link Map.Entry#getKey() key}
     * @param entriesArr var-args-arrays of entries
     * @return the sorted map, which is collected from those entries, as {@link NavigableMap},
     * @param <K> the type of key that must implement {@link Comparable}
     * @param <V> the type of value
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <K extends Comparable<K>, V> NavigableMap<K, V>
    sortedMap(MergeFunction mergeFunction, Map.Entry<K,V>... entriesArr) {
        return sortedMap(mergeFunction, Arrays.stream(entriesArr));
    }

    /**
     * Transform the stream of entries into the sorted map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the default merge-function {@link MergeFunction#OVERWRITE}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param entries stream of entries
     * @return the sorted map, which is collected from those entries, as {@link NavigableMap},
     * @param <K> the type of key that must implement {@link Comparable}
     * @param <V> the type of value
     */
    public static <K extends Comparable<K>, V> NavigableMap<K, V>
    sortedMap(Stream<Map.Entry<K,V>> entries) {
        return entries
            .filter(MoreStreams::entryIsValid)
            .collect(toSortedMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Transform the stream of entries into the sorted map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the passed {@code mergeFunction}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param mergeFunction the merge-function to handle the entries with the same {@link Map.Entry#getKey() key}
     * @param entries stream of entries
     * @return the sorted map, which is collected from those entries, as {@link NavigableMap},
     * @param <K> the type of key that must implement {@link Comparable}
     * @param <V> the type of value
     */
    public static <K extends Comparable<K>, V> NavigableMap<K, V>
    sortedMap(MergeFunction mergeFunction, Stream<Map.Entry<K,V>> entries) {
        return entries
            .filter(MoreStreams::entryIsValid)
            .collect(toSortedMap(Map.Entry::getKey, Map.Entry::getValue, mergeFunction));
    }

    /**
     * Returns to sorted copy of the passed map {@code mapToSort}
     *
     * @param mapToSort the map whose sorted copy to return
     * @return the sorted copy of the passed map {@code mapToSort}
     * @param <K> the type of key that must implement {@link Comparable}
     * @param <V> the type of value
     */
    public static <K extends Comparable<K>, V> NavigableMap<K, V>
    sortedMap(Map<K,V> mapToSort) {
        return sortedMap(mapToSort.entrySet().stream());
    }

    /**
     * Transform the var-args-arrays of entries into the linked map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the default merge-function {@link MergeFunction#OVERWRITE}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param entriesArr var-args-arrays of entries
     * @return the linked map, which is collected from {@code entries}, as {@link SequencedMap},
     * @param <K> the type of key
     * @param <V> the type of value
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <K, V> SequencedMap<K, V>
    linkedMap(Map.Entry<K,V>... entriesArr) {
        return linkedMap(Arrays.stream(entriesArr));
    }

    /**
     * Transform the var-args-arrays of entries into the linked map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the passed {@code mergeFunction}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param mergeFunction the merge-function to handle the entries with the same {@link Map.Entry#getKey() key}
     * @param entriesArr var-args-arrays of entries
     * @return the linked map, which is collected from {@code entries}, as {@link SequencedMap},
     * @param <K> the type of key
     * @param <V> the type of value
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <K, V> SequencedMap<K, V>
    linkedMap(MergeFunction mergeFunction, Map.Entry<K,V>... entriesArr) {
        return linkedMap(mergeFunction, Arrays.stream(entriesArr));
    }

    /**
     * Transform the stream of entries into the linked map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the default merge-function {@link MergeFunction#OVERWRITE}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param entries stream of entries
     * @return the linked map, which is collected from {@code entries}, as {@link SequencedMap},
     * @param <K> the type of key
     * @param <V> the type of value
     */
    public static <K, V> SequencedMap<K, V>
    linkedMap(Stream<Map.Entry<K,V>> entries) {
        return entries
            .filter(MoreStreams::entryIsValid)
            .collect(toLinkedMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * Transform the var-args-arrays of entries into the linked map,
     * where the entries with the same {@link Map.Entry#getKey() key} are merged
     * with the passed {@code mergeFunction}.
     * <hr/>
     * In order to avoid {@link NullPointerException} all invalid entries are filtered out,
     * where the filter is based on using {@link #entryIsValid(Map.Entry)} function.
     *
     * @param mergeFunction the merge-function to handle the entries with the same {@link Map.Entry#getKey() key}
     * @param entries stream of entries
     * @return the linked map, which is collected from {@code entries}, as {@link SequencedMap},
     * @param <K> the type of key
     * @param <V> the type of value
     */
    public static <K, V> SequencedMap<K, V>
    linkedMap(MergeFunction mergeFunction, Stream<Map.Entry<K,V>> entries) {
        return entries
            .filter(MoreStreams::entryIsValid)
            .collect(toLinkedMap(Map.Entry::getKey, Map.Entry::getValue, mergeFunction));
    }

    /**
     * The same as {@link #linkedMap(Map.Entry[]) linkedMap(entries...)}, but entries whose value is {@code null}
     * are kept, so a missing value stays in the map as {@code null} (for example, {@code "lat": null} in a JSON answer).
     * Entries that are {@code null} themselves or have a {@code null} key are skipped; a later entry with the same key
     * overwrites an earlier one, as with {@link MergeFunction#OVERWRITE}.
     * <hr/>
     * Create the entries with {@link #nameValue(String, Object)} or {@link #keyValue(Object, Object)}
     * (JDK's {@link Map#entry(Object, Object)} rejects {@code null} values):
     * {@snippet :
     * Map<String, Object> row = linkedMapWithNulls(
     *     nameValue("city", "Madrid"),
     *     nameValue("lat", null));      // {"city":"Madrid","lat":null}
     * }
     *
     * @param entriesArr var-args-arrays of entries
     * @return the linked map with the entries in their order, as {@link SequencedMap}
     * @param <K> the type of key
     * @param <V> the type of value
     */
    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <K, V> SequencedMap<K, V>
    linkedMapWithNulls(Map.Entry<K,V>... entriesArr) {
        SequencedMap<K, V> map = new LinkedHashMap<>();
        for (Map.Entry<K, V> entry : entriesArr) {
            if (entry != null && entry.getKey() != null) {
                map.put(entry.getKey(), entry.getValue());
            }
        }
        return map;
    }

    /**
     * In order to avoid {@link NullPointerException} in JDK's collectors
     * all entries that are {@code null} or whose key or value is {@code null} should be filtered out.
     *
     * @param entry an entry to filter
     * @return {@code true} if the entry is valid and otherwise - {@code false}
     */
    public static boolean entryIsValid(Map.Entry<?,?> entry) {
        return entry != null && entry.getKey() != null && entry.getValue() != null;
    }

    // --------------------------------------------------------------------------------------------

    private MoreStreams() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
