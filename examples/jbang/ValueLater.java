///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.reactive.CuMono;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One value that is available later, as a Mono, used as an Optional, a Stream, a CompletableFuture or a Flux.
 * Shows that a Mono is lazy, and what cache() changes (see ../reactive.md).
 * <pre>
 *   jbang examples/jbang/ValueLater.java
 * </pre>
 */
public class ValueLater {

    public static void main(String... args) {
        long t0 = System.currentTimeMillis();
        AtomicInteger calls = new AtomicInteger();

        // lazy: nothing happens yet, and each subscriber starts the work again
        Mono<String> lazy = CuMono.after(Duration.ofMillis(300), () -> "order #" + calls.incrementAndGet());
        print(t0, "created", calls.get() + " calls");

        // cache(): made once, at the first subscription, then shared
        Mono<String> later = lazy.cache();
        print(t0, "Optional", later.blockOptional());                       // waits 300 ms
        print(t0, "Stream", later.flux().toStream().toList());              // at once: cached
        print(t0, "CompletableFuture", later.toFuture().join());
        print(t0, "Flux", later.flux().collectList().block());
        print(t0, "calls with cache()", calls.get());                       // 1

        lazy.block();
        print(t0, "calls without it", calls.get());                         // 2: the lazy Mono ran again

        // at a moment; a moment that has passed: at once
        print(t0, "at", CuMono.at(Instant.now().plusMillis(200), () -> "at its moment").block());
        print(t0, "blocking call", CuMono.fromBlocking(() -> Thread.currentThread().getName()).block());
    }

    static void print(long t0, String what, Object value) {
        System.out.printf("+%4d ms  %-20s %s%n", System.currentTimeMillis() - t0, what, value);
    }
}
