///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.projectreactor:reactor-core:3.8.8
//DEPS com.fasterxml.jackson.core:jackson-databind:2.23.0
//DEPS com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.23.0

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Replays recorded events (a JSON array or JSON Lines) at the moments they happened, with Reactor and Jackson
 * only. The same with core-utils, in a third of the lines: TimedReplay.java (see ../reactive.md).
 * <pre>
 *   jbang examples/jbang/TimedReplayPlain.java examples/jbang/orders.jsonl       # as recorded, any order
 *   jbang examples/jbang/TimedReplayPlain.java examples/jbang/orders.jsonl 10    # ten times faster
 * </pre>
 * Each event has "ts" (an ISO-8601 instant) or "delayMs" (the gap after the previous event).
 */
public class TimedReplayPlain {

    /** One recorded event; unknown JSON fields are ignored. */
    public record Event(Instant ts, Long delayMs, String type, JsonNode payload) {}

    static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    // ------------------------------------------------------------------ reusable part

    /** Lazily reads a JSON array or JSON Lines file, one element at a time. */
    static <T> Flux<T> fluxOf(Path file, Class<T> type) {
        return Flux.using(
                        () -> MAPPER.readerFor(type).<T>readValues(file.toFile()),
                        it -> Flux.fromIterable(() -> it),
                        TimedReplayPlain::closeQuietly)
                .subscribeOn(Schedulers.boundedElastic()); // file IO is blocking
    }

    /**
     * Items sorted by time: each is emitted at (subscription + (time - firstTime) / speed).
     * Delays are measured from the subscription, so they don't add up over a long replay;
     * an item earlier than the previous one is emitted at once.
     */
    static <T> Flux<T> replayByTime(Flux<T> sorted, Function<T, Instant> timeOf,
                                    double speed, Scheduler timer) {
        return Flux.defer(() -> {
            long startMs = timer.now(TimeUnit.MILLISECONDS);
            AtomicReference<Instant> first = new AtomicReference<>();
            return sorted.concatMap(item -> {
                Instant time = timeOf.apply(item);
                first.compareAndSet(null, time);
                long offsetMs = (long) (Duration.between(first.get(), time).toMillis() / speed);
                return delayed(item, startMs + offsetMs - timer.now(TimeUnit.MILLISECONDS), timer);
            });
        });
    }

    /** Items in any order: buffers all of them, sorts by time, then replays. */
    static <T> Flux<T> replayByTimeUnsorted(Flux<T> items, Function<T, Instant> timeOf,
                                            double speed, Scheduler timer) {
        return replayByTime(items.sort(Comparator.comparing(timeOf)), timeOf, speed, timer);
    }

    /** Relative times: waits the item's gap after the previous item, then emits it. */
    static <T> Flux<T> replayByGap(Flux<T> items, Function<T, Duration> gapOf,
                                   double speed, Scheduler timer) {
        return items.concatMap(item ->
                delayed(item, (long) (gapOf.apply(item).toMillis() / speed), timer));
    }

    private static <T> Mono<T> delayed(T item, long waitMs, Scheduler timer) {
        return waitMs <= 0
                ? Mono.just(item)
                : Mono.just(item).delayElement(Duration.ofMillis(waitMs), timer);
    }

    private static void closeQuietly(MappingIterator<?> it) {
        try {
            it.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ the script

    public static void main(String... args) {
        Path file = Path.of(args.length > 0 ? args[0] : "examples/jbang/orders.jsonl");
        double speed = args.length > 1 ? Double.parseDouble(args[1]) : 1.0;
        boolean sorted = args.length > 2 && args[2].equals("--sorted");

        Flux<Event> events = fluxOf(file, Event.class);
        Scheduler timer = Schedulers.parallel();

        // the first element decides: "ts" -> absolute times, otherwise "delayMs" -> gaps
        Event first = events.blockFirst();
        Flux<Event> replay = first == null ? Flux.empty()
                : first.ts() == null ? replayByGap(events, e -> Duration.ofMillis(e.delayMs() == null ? 0 : e.delayMs()), speed, timer)
                : sorted ? replayByTime(events, Event::ts, speed, timer)
                : replayByTimeUnsorted(events, Event::ts, speed, timer);

        long t0 = System.currentTimeMillis();
        replay.doOnNext(e -> System.out.printf("+%6d ms  %-16s %s%n",
                        System.currentTimeMillis() - t0, e.type(), e.payload()))
                .blockLast();
    }
}
