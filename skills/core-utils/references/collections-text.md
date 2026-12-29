# Collections and text

`CuCollectors` and `CuStreams` in `org.krmdemo.core.collect`, `CuStrings` and `CuBanner` in `org.krmdemo.core.text`.

## Collectors

<!-- generated:example:collectors -->
```java
import org.krmdemo.core.collect.CuCollectors;
import org.krmdemo.core.collect.CuStreams;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.SequencedSet;
import java.util.stream.Stream;

SequencedSet<String> firstSeen = Stream.of("b", "a", "b", "c").collect(CuCollectors.toLinkedSet());
NavigableMap<String, Integer> sorted = Map.of("b", 2, "a", 1).entrySet().stream()
    .collect(CuCollectors.toSortedMap());                       // a TreeMap from entries
List<Integer> reversed = CuStreams.reversedList(1, 2, 3);
System.out.println(firstSeen + " " + sorted + " " + reversed);
```

It prints:

```text
[b, a, c] {a=1, b=2} [3, 2, 1]
```
<!-- /generated:example:collectors -->

Also `toSortedSet()`, `toLinkedList()`, `toListReversed()`, `toLinkedMap(...)`; `CuStreams.sortedSet(...)`,
`linkedSet(...)`, `keyValue(k, v)` for a `Map.Entry`.

## Words and lines

<!-- generated:example:text -->
```java
import org.krmdemo.core.text.CuStrings;
import java.util.List;
import java.util.stream.Stream;

List<String> words = CuStrings.splitWordsList("  one two\tthree ");
String lines = Stream.of("a", "b").collect(CuStrings.multiLine());   // joined with new lines
System.out.println(words + " " + lines.lines().count());
```

It prints:

```text
[one, two, three] 2
```
<!-- /generated:example:text -->

## Big letters

<!-- generated:example:banner -->
```java
import org.krmdemo.core.text.CuBanner;

String banner = CuBanner.banner("Hi").toString();   // big letters (FIGlet fonts), for a terminal
```
<!-- /generated:example:banner -->

`CuBanner.bannerFonts()` lists the fonts, `CuBanner.banner(text, font)` picks one.
