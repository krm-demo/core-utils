package org.krmdemo.core.reactive;

import org.krmdemo.core.json.CuJson;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Helpers of a {@link Flux}: JSON files as a {@code Flux}, and replays of recorded items in time,
 * to emulate the load of a real system (an OLTP workload, a queue, a sensor) in tests and demos.
 * <p>
 * A recording is a JSON array or JSON Lines file where every item has its time, absolute (an {@link Instant})
 * or relative (a gap after the previous item). The replay emits each item at its moment, as fast as recorded
 * or {@code speed} times faster:
 * {@snippet class=org.krmdemo.core.reactive.CuFluxTest region=replay-by-time}
 * <p>
 * The methods without a {@link Scheduler} wait on {@link Schedulers#parallel()}, which the virtual time of
 * {@code StepVerifier.withVirtualTime} replaces, so a replay of hours is tested in milliseconds, exactly.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 *
 * @see CuMono
 * @see CuJson#jsonStreamFromFile(Path, Class)
 */
public final class CuFlux {

    /**
     * The values of a JSON array or JSON Lines file, read lazily one at a time
     * ({@link CuJson#jsonStreamFromFile(Path, Class)} as a {@code Flux}).
     * The file is opened at each subscription and closed when the {@code Flux} completes, fails or is cancelled;
     * it is read on {@link Schedulers#boundedElastic()}, because reading a file blocks.
     * {@snippet class=org.krmdemo.core.reactive.CuFluxTest region=flux-of}
     *
     * @param jsonFile  the file to read
     * @param itemClass the type of each value (unknown JSON fields are ignored, {@code java.time} values work)
     * @param <T>       the type of each value
     * @return a lazy {@code Flux} of the values, in the order of the file
     */
    public static <T> Flux<T> fluxOf(Path jsonFile, Class<T> itemClass) {
        Objects.requireNonNull(jsonFile, "jsonFile");
        Objects.requireNonNull(itemClass, "itemClass");
        return Flux.using(
                () -> CuJson.jsonStreamFromFile(jsonFile, itemClass),
                (Stream<T> stream) -> Flux.fromStream(stream),
                Stream::close)
            .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Replays items that are sorted by time: the first one at once, every other one at
     * {@code (its time - the time of the first) / speed} after the subscription.
     * <p>
     * The items are read one by one, so a large file is never held in memory. Each moment is counted
     * from the subscription, not from the previous item, so small delays of the timer don't add up
     * over a long replay. An item earlier than the one before it is emitted at once.
     * For items in any order use {@link #replayByTimeUnsorted(Flux, Function, double)}.
     *
     * @param sorted the items, sorted by their time
     * @param timeOf the time of an item
     * @param speed  {@code 1.0} as recorded, {@code 10.0} ten times faster, {@code 0.5} twice slower
     * @param <T>    the type of the items
     * @return a lazy {@code Flux} that emits each item at its moment
     */
    public static <T> Flux<T> replayByTime(Flux<T> sorted, Function<? super T, Instant> timeOf, double speed) {
        return replayByTime(sorted, timeOf, speed, Schedulers.parallel());
    }

    /**
     * The same as {@link #replayByTime(Flux, Function, double)}, with the clock and the waiting of the given scheduler.
     *
     * @param sorted the items, sorted by their time
     * @param timeOf the time of an item
     * @param speed  {@code 1.0} as recorded, {@code 10.0} ten times faster
     * @param timer  the scheduler that measures the time
     * @param <T>    the type of the items
     * @return a lazy {@code Flux} that emits each item at its moment
     */
    public static <T> Flux<T> replayByTime(Flux<T> sorted, Function<? super T, Instant> timeOf,
                                           double speed, Scheduler timer) {
        Objects.requireNonNull(sorted, "sorted");
        Objects.requireNonNull(timeOf, "timeOf");
        checkSpeed(speed);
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

    /**
     * Replays items in any order by their time: all of them are read and sorted first (so they are held in memory
     * and the first one appears only after the last one is read), then replayed as by
     * {@link #replayByTime(Flux, Function, double)}.
     * {@snippet class=org.krmdemo.core.reactive.CuFluxTest region=replay-unsorted}
     *
     * @param items  the items in any order
     * @param timeOf the time of an item
     * @param speed  {@code 1.0} as recorded, {@code 10.0} ten times faster
     * @param <T>    the type of the items
     * @return a lazy {@code Flux} that emits each item at its moment
     */
    public static <T> Flux<T> replayByTimeUnsorted(Flux<T> items, Function<? super T, Instant> timeOf, double speed) {
        return replayByTimeUnsorted(items, timeOf, speed, Schedulers.parallel());
    }

    /**
     * The same as {@link #replayByTimeUnsorted(Flux, Function, double)}, with the clock and the waiting of the given scheduler.
     *
     * @param items  the items in any order
     * @param timeOf the time of an item
     * @param speed  {@code 1.0} as recorded, {@code 10.0} ten times faster
     * @param timer  the scheduler that measures the time
     * @param <T>    the type of the items
     * @return a lazy {@code Flux} that emits each item at its moment
     */
    public static <T> Flux<T> replayByTimeUnsorted(Flux<T> items, Function<? super T, Instant> timeOf,
                                                   double speed, Scheduler timer) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(timeOf, "timeOf");
        Comparator<T> byTime = Comparator.comparing(timeOf::apply);
        return replayByTime(items.sort(byTime), timeOf, speed, timer);
    }

    /**
     * Replays items with relative times: each one is emitted {@code gap / speed} after the previous one
     * (the first one after its gap from the subscription). A {@code null} or negative gap means at once.
     * {@snippet class=org.krmdemo.core.reactive.CuFluxTest region=replay-by-gap}
     *
     * @param items the items in their order
     * @param gapOf the gap of an item after the previous one
     * @param speed {@code 1.0} as recorded, {@code 10.0} ten times faster
     * @param <T>   the type of the items
     * @return a lazy {@code Flux} that emits each item after its gap
     */
    public static <T> Flux<T> replayByGap(Flux<T> items, Function<? super T, Duration> gapOf, double speed) {
        return replayByGap(items, gapOf, speed, Schedulers.parallel());
    }

    /**
     * The same as {@link #replayByGap(Flux, Function, double)}, waiting on the given scheduler.
     *
     * @param items the items in their order
     * @param gapOf the gap of an item after the previous one
     * @param speed {@code 1.0} as recorded, {@code 10.0} ten times faster
     * @param timer the scheduler that measures the gaps
     * @param <T>   the type of the items
     * @return a lazy {@code Flux} that emits each item after its gap
     */
    public static <T> Flux<T> replayByGap(Flux<T> items, Function<? super T, Duration> gapOf,
                                          double speed, Scheduler timer) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(gapOf, "gapOf");
        checkSpeed(speed);
        return items.concatMap(item -> {
            Duration gap = gapOf.apply(item);
            return delayed(item, gap == null ? 0 : (long) (gap.toMillis() / speed), timer);
        });
    }

    private static <T> Mono<T> delayed(T item, long waitMs, Scheduler timer) {
        return waitMs <= 0
            ? Mono.just(item)
            : Mono.just(item).delayElement(Duration.ofMillis(waitMs), timer);
    }

    private static void checkSpeed(double speed) {
        if (!(speed > 0) || Double.isInfinite(speed)) {
            throw new IllegalArgumentException("the speed must be a positive number, but it is " + speed);
        }
    }

    private CuFlux() {
        // prohibit the creation of utility-class instance
    }
}
