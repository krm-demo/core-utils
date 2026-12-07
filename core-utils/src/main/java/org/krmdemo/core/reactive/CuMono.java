package org.krmdemo.core.reactive;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Short factories of a {@link Mono}: one value that is available later.
 * <p>
 * A {@code Mono} already turns into everything else, so these methods return a plain {@code Mono}:
 * {@code blockOptional()} gives an {@code Optional}, {@code flux().toStream()} a {@code Stream},
 * {@code toFuture()} a {@code CompletableFuture} and {@code flux()} a {@code Flux}.
 * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=value-later}
 * <p>
 * Two things to know about every {@code Mono}:
 * <ul>
 *   <li><b>It is lazy.</b> Nothing happens before a subscription, and every subscriber starts the work again.
 *       Add {@code .cache()} when all subscribers should share one value.</li>
 *   <li><b>{@code block()} belongs to the edges</b>: {@code main}, tests, plain threads. On a thread of
 *       Reactor (like {@link Schedulers#parallel()}) it throws {@code IllegalStateException}.</li>
 * </ul>
 * The methods without a {@link Scheduler} wait on {@link Schedulers#parallel()}, which the virtual time of
 * {@code StepVerifier.withVirtualTime} replaces, so a test of hours takes milliseconds.
 * <p>
 * {@link #flaky(int, Supplier)} fails on purpose, to learn and test retries, backoff and timeouts.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 *
 * @see CuFlux
 */
public final class CuMono {

    /**
     * A value made by {@code supplier} after {@code delay}, counted from the subscription.
     * A {@code null} from the supplier gives an empty {@code Mono}; an exception gives an error.
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=after}
     * A slow value against a timeout, retried:
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=timeout-retry}
     *
     * @param delay    how long to wait after the subscription
     * @param supplier makes the value when the time comes (on the thread of the scheduler)
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} of the value
     */
    public static <T> Mono<T> after(Duration delay, Supplier<? extends T> supplier) {
        return after(delay, supplier, Schedulers.parallel());
    }

    /**
     * The same as {@link #after(Duration, Supplier)}, waiting on the given scheduler.
     *
     * @param delay    how long to wait after the subscription
     * @param supplier makes the value when the time comes
     * @param timer    the scheduler that measures the delay and runs the supplier
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} of the value
     */
    public static <T> Mono<T> after(Duration delay, Supplier<? extends T> supplier, Scheduler timer) {
        Objects.requireNonNull(delay, "delay");
        Objects.requireNonNull(supplier, "supplier");
        return Mono.delay(delay, timer).then(Mono.<T>fromSupplier(supplier));
    }

    /**
     * A value made by {@code supplier} at the moment {@code time}, or at once when that moment has passed.
     * The time is compared at the subscription with the clock of the scheduler (the virtual clock in tests,
     * which starts at {@link Instant#EPOCH}).
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=at}
     *
     * @param time     when the value should appear
     * @param supplier makes the value when the time comes
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} of the value
     */
    public static <T> Mono<T> at(Instant time, Supplier<? extends T> supplier) {
        return at(time, supplier, Schedulers.parallel());
    }

    /**
     * The same as {@link #at(Instant, Supplier)}, with the clock and the waiting of the given scheduler.
     *
     * @param time     when the value should appear
     * @param supplier makes the value when the time comes
     * @param timer    the scheduler whose clock is compared with {@code time}
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} of the value
     */
    public static <T> Mono<T> at(Instant time, Supplier<? extends T> supplier, Scheduler timer) {
        Objects.requireNonNull(time, "time");
        return Mono.defer(() -> {
            long waitMs = time.toEpochMilli() - timer.now(TimeUnit.MILLISECONDS);
            return after(Duration.ofMillis(Math.max(0, waitMs)), supplier, timer);
        });
    }

    /**
     * A blocking call (JDBC, a file, an old HTTP client) as a {@code Mono}, run on
     * {@link Schedulers#boundedElastic()}, the scheduler of Reactor meant for blocking work, so it never
     * blocks the threads that run the pipelines. A {@code null} result gives an empty {@code Mono}.
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=from-blocking}
     *
     * @param call the blocking call; it runs once per subscription
     * @param <T>  the type of the result
     * @return a lazy {@code Mono} of the result
     */
    public static <T> Mono<T> fromBlocking(Callable<? extends T> call) {
        return fromBlocking(call, Schedulers.boundedElastic());
    }

    /**
     * The same as {@link #fromBlocking(Callable)}, run on the given scheduler.
     *
     * @param call      the blocking call; it runs once per subscription
     * @param scheduler where the call runs
     * @param <T>       the type of the result
     * @return a lazy {@code Mono} of the result
     */
    public static <T> Mono<T> fromBlocking(Callable<? extends T> call, Scheduler scheduler) {
        Objects.requireNonNull(call, "call");
        return Mono.<T>fromCallable(call).subscribeOn(scheduler);
    }

    /**
     * The error of {@link #flaky(int, Supplier)}: a failure on purpose, to be retried.
     */
    public static class FlakyException extends RuntimeException {

        /** which failure this is: 1, 2, ... */
        private final int failure;

        /**
         * @param failure which failure this is: 1, 2, ...
         * @param of      how many failures there are before the first success
         */
        public FlakyException(int failure, int of) {
            super("failure " + failure + " of " + of);
            this.failure = failure;
        }

        /** @return which failure this is: 1, 2, ... */
        public int getFailure() {
            return failure;
        }
    }

    /**
     * A {@code Mono} that fails its first {@code failures} subscriptions with a {@link FlakyException} and succeeds
     * from then on, like a service that is not ready yet. It is the toy to learn retries with: {@code retry(n)},
     * {@code retryWhen(Retry.backoff(...))}, {@code timeout(...)}. The returned instance counts its subscriptions,
     * and every retry is a new subscription.
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=flaky-retry}
     * With a backoff, the waiting between the attempts runs on {@link Schedulers#parallel()}, so virtual time works:
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=flaky-backoff}
     * When the retries run out, the error tells so, with the last failure as its cause:
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=flaky-exhausted}
     * <p>Tests: {@cu.tested}</p>
     *
     * @param failures how many subscriptions fail before the first success (0: it never fails)
     * @param supplier makes the value of a successful subscription
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} that fails {@code failures} times, then gives the value
     */
    public static <T> Mono<T> flaky(int failures, Supplier<? extends T> supplier) {
        return flaky(failures, supplier, FlakyException::new);
    }

    /**
     * The same as {@link #flaky(int, Supplier)}, with errors of your own, for example to check that
     * only the errors worth it are retried:
     * {@snippet class=org.krmdemo.core.reactive.CuMonoTest region=flaky-filter}
     *
     * @param failures how many subscriptions fail before the first success (0: it never fails)
     * @param supplier makes the value of a successful subscription
     * @param errorOf  makes the error of a failure from (which failure: 1, 2, ..., how many failures)
     * @param <T>      the type of the value
     * @return a lazy {@code Mono} that fails {@code failures} times, then gives the value
     */
    public static <T> Mono<T> flaky(int failures, Supplier<? extends T> supplier,
                                    BiFunction<Integer, Integer, ? extends Throwable> errorOf) {
        if (failures < 0) {
            throw new IllegalArgumentException("the number of failures must not be negative, but it is " + failures);
        }
        Objects.requireNonNull(supplier, "supplier");
        Objects.requireNonNull(errorOf, "errorOf");
        AtomicInteger subscriptions = new AtomicInteger();
        return Mono.defer(() -> {
            int attempt = subscriptions.incrementAndGet();
            return attempt <= failures
                ? Mono.<T>error(errorOf.apply(attempt, failures))
                : Mono.<T>fromSupplier(supplier);
        });
    }

    private CuMono() {
        // prohibit the creation of utility-class instance
    }
}
