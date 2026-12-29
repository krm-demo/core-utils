# Mono and Flux with core-utils

[core-utils](../README.md) › [See it](../README.md#docs) › **Mono and Flux** · [🗺️ Site map](https://krm-demo.github.io/core-utils/)\
[examples](README.md) · JavaDoc: [`CuFlux`](https://krm-demo.github.io/core-utils/latest/core-utils/org/krmdemo/core/reactive/CuFlux.html),
[`CuMono`](https://krm-demo.github.io/core-utils/latest/core-utils/org/krmdemo/core/reactive/CuMono.html)

core-utils brings [Project Reactor](https://projectreactor.io) with it, the library of `Mono` (one value, later)
and `Flux` (many values, over time), and adds a few helpers on top of it:

- **`CuFlux`**: a JSON array or JSON Lines file as a `Flux`, and **replays of recorded items in time**, to emulate
  the load of a real system (orders, payments, sensor readings) in tests and demos.
- **`CuMono`**: one value after a delay or at a moment, a blocking call made safe for a pipeline, and a service
  that fails on purpose, to learn retries, backoff and timeouts.
- **`CuJson.jsonStreamFromFile`**: the same file reading as a plain `java.util.stream.Stream`, without Reactor.

Every example below is a [JBang](https://www.jbang.dev/) script in [`jbang/`](jbang): one `.java` file, no build.
Run them from the root of a clone. The JUnit tests of the helpers are examples too, with virtual time:
[`CuFluxTest`](../core-utils/src/test/java/org/krmdemo/core/reactive/CuFluxTest.java),
[`CuMonoTest`](../core-utils/src/test/java/org/krmdemo/core/reactive/CuMonoTest.java); the JavaDoc shows parts of them.

> These helpers are on Maven Central since the line `21.41`: add `io.github.krm-demo:core-utils` and nothing else
> (`reactor-core` comes with it). `TimedReplayPlain.java` needs nothing but JBang.

## A recorded workload, replayed in time

A recording is a file of events, each with the moment it happened. JSON Lines (one event per line) is handy for
recordings, because a line can be appended at any time; a JSON array works the same way.
[`jbang/orders.jsonl`](jbang/orders.jsonl), deliberately out of order:

```json
{"ts":"2026-12-07T10:00:00.000Z","type":"order.created","payload":{"id":1}}
{"ts":"2026-12-07T10:00:03.000Z","type":"payment.ok","payload":{"id":1}}
{"ts":"2026-12-07T10:00:00.500Z","type":"order.created","payload":{"id":2}}
{"ts":"2026-12-07T10:00:01.200Z","type":"order.created","payload":{"id":3}}
{"ts":"2026-12-07T10:00:02.100Z","type":"payment.failed","payload":{"id":2}}
```

The replay emits each event at its moment, as recorded or faster:

```bash
jbang examples/jbang/TimedReplay.java examples/jbang/orders.jsonl        # as recorded: 3 seconds
jbang examples/jbang/TimedReplay.java examples/jbang/orders.jsonl 10     # ten times faster
```

```text
+     0 ms  order.created    {"id":1}
+   501 ms  order.created    {"id":2}
+  1201 ms  order.created    {"id":3}
+  2101 ms  payment.failed   {"id":2}
+  3001 ms  payment.ok       {"id":1}
```

Events with `"delayMs"` (the gap after the previous one) instead of `"ts"` are replayed by their gaps.
A large file that is already sorted streams with `--sorted`: it is never held in memory.

### With core-utils and without it

The same script twice, with the same output:

| | [`TimedReplay.java`](jbang/TimedReplay.java), with core-utils | [`TimedReplayPlain.java`](jbang/TimedReplayPlain.java), without |
|---|---|---|
| lines | 44 | 124 |
| `//DEPS` | one: `core-utils` | three: `reactor-core`, `jackson-databind`, `jackson-datatype-jsr310`, versions to keep in step |
| JSON reading | `CuFlux.fluxOf(file, Event.class)` | an `ObjectMapper` set up for `java.time` and unknown fields, a `MappingIterator`, closing the file on cancel |
| replay | `CuFlux.replayByTimeUnsorted(events, Event::ts, speed)` | 50 lines of `concatMap`, `delayElement` and a clock |
| tested | by the build of core-utils, with virtual time, on every push | by you |

The heart of the script with core-utils:

```java
import com.fasterxml.jackson.databind.JsonNode;
import org.krmdemo.core.reactive.CuFlux;
import reactor.core.publisher.Flux;
import java.time.Instant;

record Event(Instant ts, Long delayMs, String type, JsonNode payload) {}

Flux<Event> events = CuFlux.fluxOf(file, Event.class);
CuFlux.replayByTimeUnsorted(events, Event::ts, speed)
    .doOnNext(e -> System.out.println(e.type() + " " + e.payload()))
    .blockLast();
```

What `replayByTime` does inside, in short: every item is delayed until
`subscription + (its time - the first time) / speed`. The moment is counted from the subscription, not from the
previous item, so the small delays of the timer don't add up over an hour of replay:

```java
import reactor.core.publisher.Mono;
import java.time.Duration;
import static java.util.concurrent.TimeUnit.MILLISECONDS;

sorted.concatMap(item -> {
    long wait = startMs + offsetMs(item) - timer.now(MILLISECONDS);
    return wait <= 0 ? Mono.just(item) : Mono.just(item).delayElement(Duration.ofMillis(wait), timer);
})
```

### In a test: an hour in no time

`StepVerifier.withVirtualTime` (from `reactor-test`) replaces the clock of Reactor, so the test checks every moment
exactly and takes milliseconds. From [`CuFluxTest`](../core-utils/src/test/java/org/krmdemo/core/reactive/CuFluxTest.java):

```java
import org.krmdemo.core.reactive.CuFlux;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;   // reactor-test, for tests
import java.time.Duration;

Flux<Tick> recorded = Flux.just(
    new Tick(T0, "a"),
    new Tick(T0.plusMillis(500), "b"),
    new Tick(T0.plusSeconds(3), "c"));

// elapsed(): the milliseconds since the previous item; the virtual time takes no real time
StepVerifier.withVirtualTime(() -> CuFlux.replayByTime(recorded, Tick::ts, 1.0)
        .elapsed().map(t -> t.getT1() + "ms " + t.getT2().name()))
    .thenAwait(Duration.ofHours(1))
    .expectNext("0ms a", "500ms b", "2500ms c")
    .verifyComplete();
```

To feed several consumers from one replay, as a real system does, make it hot: `replay.share()`, or
`replay.publish().autoConnect(2)` to start when both consumers are there. Without it, every subscriber starts
its own replay from the beginning.

## One value, later

[`ValueLater.java`](jbang/ValueLater.java): a `Mono` is the "value that is available later", and it turns into
anything else:

```bash
jbang examples/jbang/ValueLater.java
```

```java
import org.krmdemo.core.reactive.CuMono;
import reactor.core.publisher.Mono;
import java.time.Duration;

Mono<String> later = CuMono.after(Duration.ofMillis(300), () -> "order #42").cache();

later.blockOptional();        // Optional<String>
later.flux().toStream();      // Stream<String>
later.toFuture();             // CompletableFuture<String>
later.flux();                 // Flux<String>
```

Here core-utils saves less: each helper is one or two lines of Reactor, and the names say what they do.

| core-utils | Reactor only |
|---|---|
| `CuMono.after(delay, supplier)` | `Mono.delay(delay).then(Mono.fromSupplier(supplier))` |
| `CuMono.at(instant, supplier)` | `Mono.defer(() -> Mono.delay(Duration.between(Instant.now(), instant)) ...)`, and not a negative delay |
| `CuMono.fromBlocking(call)` | `Mono.fromCallable(call).subscribeOn(Schedulers.boundedElastic())` |

The script also shows the two things to learn first about every `Mono`:

- **It is lazy.** Nothing happens before a subscription, and every subscriber starts the work again;
  `cache()` makes the value once and shares it.
- **`block()` belongs to the edges**: `main`, tests, plain threads. On a thread of Reactor it throws
  `IllegalStateException`.

## Retries, backoff and timeouts

`CuMono.flaky(n, supplier)` fails its first `n` subscriptions on purpose and succeeds from then on, like a service
that is not ready yet. It is a toy to learn retries with. [`Retries.java`](jbang/Retries.java) shows each attempt
in real time:

```bash
jbang examples/jbang/Retries.java        # fails 3 times, then answers
jbang examples/jbang/Retries.java 6      # 6 failures: more than the 5 retries
```

```text
+   0 ms  == backoff, at most 5 retries
+   2 ms  attempt
+   3 ms    failure 1 of 3
+ 105 ms  attempt
+ 105 ms    failure 2 of 3
+ 306 ms  attempt
+ 306 ms    failure 3 of 3
+ 707 ms  attempt
+ 708 ms  answer: ready
+ 708 ms  == timeout, 2 retries
+ 708 ms  attempt
+ 809 ms  attempt
+ 910 ms  attempt
+1011 ms  gave up: TimeoutException
```

What to see in it:

- **Every retry is a new subscription.** That's why `retry` works at all: a `Mono` is a recipe, and a retry runs
  it again. It's also why `flaky` can count: the instance counts its subscriptions.
- **`retry(n)` tries again at once; `Retry.backoff(n, first)` waits longer each time** (100, 200, 400 ms ...),
  so a struggling service gets room to recover. Normally keep the random `jitter`, so that many clients don't
  retry at the same moment; the example turns it off to make the timing plain.
- **When the retries run out**, the error says so (`Exceptions.isRetryExhausted`), with the last failure as its cause.
- **`timeout(d)` cancels a slow attempt** and fails; put `retry` after it to try again.

The same in tests, with virtual time, from [`CuMonoTest`](../core-utils/src/test/java/org/krmdemo/core/reactive/CuMonoTest.java):

```java
import org.krmdemo.core.reactive.CuMono;
import reactor.test.StepVerifier;
import reactor.util.retry.Retry;
import java.time.Duration;

// waits 100 ms, then 200 ms (doubling, no random jitter): the value comes at 300 ms
StepVerifier.withVirtualTime(() -> CuMono.flaky(2, () -> "ready")
        .retryWhen(Retry.backoff(3, Duration.ofMillis(100)).jitter(0)))
    .expectSubscription()
    .expectNoEvent(Duration.ofMillis(299))
    .thenAwait(Duration.ofMillis(1))
    .expectNext("ready")
    .verifyComplete();
```

```java
import org.krmdemo.core.reactive.CuMono;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.retry.Retry;

// a bad request does not get better: retry only the failures that may pass next time
Mono<String> badRequest = CuMono.flaky(1, () -> "ready", (failure, of) -> new IllegalArgumentException("bad request"))
    .retryWhen(Retry.max(3).filter(CuMono.FlakyException.class::isInstance));
StepVerifier.create(badRequest).verifyErrorMessage("bad request");
```

Without core-utils, `flaky` is a counter and a `Mono.defer`; core-utils adds the parameters check, an exception
that says which failure it is, and the tests:

```java
import reactor.core.publisher.Mono;
import java.util.concurrent.atomic.AtomicInteger;

AtomicInteger subscriptions = new AtomicInteger();
Mono<String> service = Mono.defer(() -> subscriptions.incrementAndGet() <= 3
    ? Mono.error(new IllegalStateException("not ready"))
    : Mono.just("ready"));
```

## Without Reactor

The reading part needs no Reactor at all:

```java
import org.krmdemo.core.json.CuJson;
import java.nio.file.Path;
import java.util.stream.Stream;

try (Stream<Trade> trades = CuJson.jsonStreamFromFile(Path.of("trades.jsonl"), Trade.class)) {
    trades.filter(t -> t.qty() > 100).forEach(System.out::println);
}
```

A JSON array or JSON Lines, one value at a time, with `java.time` values and unknown fields ignored.
