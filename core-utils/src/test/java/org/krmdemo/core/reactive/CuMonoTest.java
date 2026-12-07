package org.krmdemo.core.reactive;

import org.junit.jupiter.api.Test;
import reactor.core.Exceptions;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A unit-test to verify the utility-class {@link CuMono}; its regions are shown in the JavaDoc of {@link CuMono}.
 */
class CuMonoTest {

    @Test
    void after_valueLater() {
        // @start region="value-later"
        // one value, available later; cache(): every subscriber gets the same value, made once
        Mono<String> later = CuMono.after(Duration.ofMillis(50), () -> "order #42").cache();

        assertThat(later.blockOptional()).contains("order #42");                       // Optional
        assertThat(later.flux().toStream()).containsExactly("order #42");               // Stream
        assertThat(later.toFuture().join()).isEqualTo("order #42");                     // CompletableFuture
        assertThat(later.flux().collectList().block()).containsExactly("order #42");    // Flux
        // @end
    }

    @Test
    void after_virtualTime() {
        // @start region="after"
        // virtual time: two hours pass in no time, and the test sees exactly when the value appears
        StepVerifier.withVirtualTime(() -> CuMono.after(Duration.ofHours(2), () -> "ready"))
            .expectSubscription()
            .expectNoEvent(Duration.ofHours(1))      // nothing during the first hour
            .thenAwait(Duration.ofHours(1))          // the second hour
            .expectNext("ready")
            .verifyComplete();
        // @end
    }

    @Test
    void after_isLazyUnlessCached() {
        AtomicInteger calls = new AtomicInteger();
        Mono<Integer> lazy = CuMono.after(Duration.ofMillis(10), calls::incrementAndGet);
        assertThat(calls).hasValue(0);                 // nothing happens before a subscription
        lazy.block();
        lazy.block();
        assertThat(calls).hasValue(2);                 // every subscriber starts the work again
        Mono<Integer> cached = lazy.cache();
        cached.block();
        cached.block();
        assertThat(calls).hasValue(3);                 // cache(): made once, shared
    }

    @Test
    void after_nullIsEmpty() {
        StepVerifier.withVirtualTime(() -> CuMono.<String>after(Duration.ofSeconds(1), () -> null))
            .expectSubscription()
            .thenAwait(Duration.ofSeconds(1))
            .verifyComplete();
    }

    @Test
    void after_exceptionIsError() {
        StepVerifier.withVirtualTime(() -> CuMono.<String>after(Duration.ofSeconds(1), () -> {
                throw new IllegalStateException("not ready");
            }))
            .expectSubscription()
            .thenAwait(Duration.ofSeconds(1))
            .verifyErrorMessage("not ready");
    }

    @Test
    void at_virtualTime() {
        // @start region="at"
        // the virtual clock starts at the epoch
        StepVerifier.withVirtualTime(() -> CuMono.at(Instant.EPOCH.plusSeconds(30), () -> "at 00:00:30"))
            .expectSubscription()
            .expectNoEvent(Duration.ofSeconds(29))
            .thenAwait(Duration.ofSeconds(1))
            .expectNext("at 00:00:30")
            .verifyComplete();

        // a moment that has passed: at once
        assertThat(CuMono.at(Instant.now().minusSeconds(60), () -> "late").block()).isEqualTo("late");
        // @end
    }

    @Test
    void fromBlocking_onBoundedElastic() {
        // @start region="from-blocking"
        // a blocking call runs on boundedElastic, never on the threads that run the pipelines
        Mono<String> threadName = CuMono.fromBlocking(() -> Thread.currentThread().getName());
        assertThat(threadName.block()).startsWith("boundedElastic");
        // @end
    }

    @Test
    void fromBlocking_nullIsEmpty() {
        assertThat(CuMono.<String>fromBlocking(() -> null).blockOptional()).isEmpty();
    }

    @Test
    void fromBlocking_runsOncePerSubscription() {
        AtomicInteger calls = new AtomicInteger();
        Mono<Integer> call = CuMono.fromBlocking(calls::incrementAndGet);
        assertThat(calls).hasValue(0);
        assertThat(call.block()).isEqualTo(1);
        assertThat(call.block()).isEqualTo(2);
    }

    // ------------------------------------------------------------------------------- flaky: retries, backoff, timeouts

    @Test
    void flaky_retry() {
        // @start region="flaky-retry"
        // two failures, then "ready"; every retry is a new subscription
        StepVerifier.create(CuMono.flaky(2, () -> "ready"))
            .verifyErrorMessage("failure 1 of 2");
        StepVerifier.create(CuMono.flaky(2, () -> "ready").retry(1))
            .verifyErrorMessage("failure 2 of 2");             // one retry is not enough
        StepVerifier.create(CuMono.flaky(2, () -> "ready").retry(2))
            .expectNext("ready")
            .verifyComplete();
        // @end
    }

    @Test
    void flaky_eachRetryIsSubscription() {
        AtomicInteger attempts = new AtomicInteger();
        String value = CuMono.flaky(2, () -> "ready")
            .doOnSubscribe(s -> attempts.incrementAndGet())
            .retry(5)
            .block();
        assertThat(value).isEqualTo("ready");
        assertThat(attempts).hasValue(3);
    }

    @Test
    void flaky_backoff() {
        // @start region="flaky-backoff"
        // waits 100 ms, then 200 ms (doubling, no random jitter): the value comes at 300 ms
        StepVerifier.withVirtualTime(() -> CuMono.flaky(2, () -> "ready")
                .retryWhen(Retry.backoff(3, Duration.ofMillis(100)).jitter(0)))
            .expectSubscription()
            .expectNoEvent(Duration.ofMillis(299))
            .thenAwait(Duration.ofMillis(1))
            .expectNext("ready")
            .verifyComplete();
        // @end
    }

    @Test
    void flaky_backoffExhausted() {
        // @start region="flaky-exhausted"
        // five failures, but only two retries: the error says so, and its cause is the last failure
        StepVerifier.withVirtualTime(() -> CuMono.flaky(5, () -> "ready")
                .retryWhen(Retry.backoff(2, Duration.ofMillis(100)).jitter(0)))
            .expectSubscription()
            .thenAwait(Duration.ofSeconds(1))
            .expectErrorSatisfies(e -> {
                assertThat(Exceptions.isRetryExhausted(e)).isTrue();
                assertThat(e.getCause()).isInstanceOf(CuMono.FlakyException.class).hasMessage("failure 3 of 5");
            })
            .verify();
        // @end
    }

    @Test
    void flaky_fixedDelay() {
        StepVerifier.withVirtualTime(() -> CuMono.flaky(3, () -> "ready")
                .retryWhen(Retry.fixedDelay(5, Duration.ofSeconds(1))))
            .expectSubscription()
            .expectNoEvent(Duration.ofMillis(2999))
            .thenAwait(Duration.ofMillis(1))
            .expectNext("ready")
            .verifyComplete();
    }

    @Test
    void flaky_retryOnlyWhatIsWorthIt() {
        // @start region="flaky-filter"
        // a bad request does not get better: retry only the failures that may pass next time
        Mono<String> badRequest = CuMono.flaky(1, () -> "ready", (failure, of) -> new IllegalArgumentException("bad request"))
            .retryWhen(Retry.max(3).filter(CuMono.FlakyException.class::isInstance));
        StepVerifier.create(badRequest).verifyErrorMessage("bad request");
        // @end
    }

    @Test
    void flaky_timeoutAndRetry() {
        // @start region="timeout-retry"
        // a slow answer (5 s) against timeout(1 s): retry(2) tries three times, then the TimeoutException stays
        StepVerifier.withVirtualTime(() -> CuMono.after(Duration.ofSeconds(5), () -> "slow")
                .timeout(Duration.ofSeconds(1))
                .retry(2))
            .expectSubscription()
            .expectNoEvent(Duration.ofMillis(2999))
            .thenAwait(Duration.ofMillis(1))
            .verifyError(TimeoutException.class);
        // @end
    }

    @Test
    void flaky_noFailures() {
        assertThat(CuMono.flaky(0, () -> "ready").block()).isEqualTo("ready");
    }

    @Test
    void flaky_negativeFailures() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuMono.flaky(-1, () -> "ready"));
    }

    @Test
    void flaky_exceptionTellsWhichFailure() {
        CuMono.FlakyException e = assertThrows(CuMono.FlakyException.class, () -> CuMono.flaky(1, () -> "ready").block());
        assertThat(e.getFailure()).isEqualTo(1);
        assertThat(e).hasMessage("failure 1 of 1");
    }
}
