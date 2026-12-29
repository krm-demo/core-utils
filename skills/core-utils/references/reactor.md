# Reactor helpers

`CuFlux` and `CuMono` in `org.krmdemo.core.reactive`. `reactor-core` comes with core-utils.

## Replay recorded events in time

<!-- generated:example:replay -->
```java
import org.krmdemo.core.reactive.CuFlux;
import reactor.core.publisher.Flux;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

Path file = Files.createTempDirectory("replay").resolve("events.jsonl");   // a Path, not a File
Files.writeString(file, """
    {"ts": "2026-12-29T10:00:00Z", "type": "login"}
    {"ts": "2026-12-29T10:00:01Z", "type": "click"}
    {"ts": "2026-12-29T10:00:02Z", "type": "logout"}
    """);
record Event(Instant ts, String type) {}
Flux<Event> recorded = CuFlux.fluxOf(file, Event.class);              // JSON Lines or a JSON array, lazily
Flux<Event> replay = CuFlux.replayByTime(recorded, Event::ts, 10.0);  // 10 times faster than recorded
long start = System.nanoTime();
replay.doOnNext(e -> System.out.println(e.type()))                   // each one at its time
    .blockLast();                                                     // wait until the last one
long ms = (System.nanoTime() - start) / 1_000_000;                    // 2 s recorded: about 200 ms or more
System.out.println(ms >= 180 ? "replayed in about 0.2 s or more" : "too fast: " + ms + " ms");  // coarse clocks
```

It prints:

```text
login
click
logout
replayed in about 0.2 s or more
```
<!-- /generated:example:replay -->

A recording is a JSON array or JSON Lines file where every item has its time. `replayByTime(sorted, timeOf, speed)`
emits each item at `(its time - the first time) / speed` after the subscription; `replayByTimeUnsorted` sorts first,
`replayByGap(items, gapOf, speed)` takes a `Duration` after the previous item instead of a time. Each method also
takes a `Scheduler`. In a test, `StepVerifier.withVirtualTime(() -> CuFlux.replayByTime(...))` with
`.thenAwait(Duration.ofHours(1))` replays an hour at once.

## Delayed and flaky values

<!-- generated:example:mono -->
```java
import org.krmdemo.core.reactive.CuMono;
import reactor.core.publisher.Mono;
import java.time.Duration;

Mono<String> later = CuMono.after(Duration.ofMillis(50), () -> "done");   // a value after a delay
Mono<String> flaky = CuMono.flaky(2, () -> "ok").retry(2);                // fails twice, then works: for tests
System.out.println(later.block() + " " + flaky.block());
```

It prints:

```text
done ok
```
<!-- /generated:example:mono -->

`CuMono.at(instant, supplier)` at a moment, `CuMono.fromBlocking(callable)` runs a blocking call on
`boundedElastic`, `CuMono.flaky(n, supplier)` fails `n` times with `FlakyException` before it works.
