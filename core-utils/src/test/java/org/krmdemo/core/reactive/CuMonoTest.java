package org.krmdemo.core.reactive;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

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
}
