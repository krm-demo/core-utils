///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import org.krmdemo.core.reactive.CuMono;
import reactor.core.Exceptions;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;

/**
 * Retries, backoff and timeouts, on a service that fails on purpose (see ../reactive.md).
 * <pre>
 *   jbang examples/jbang/Retries.java        # the service fails 3 times, then answers
 *   jbang examples/jbang/Retries.java 6      # 6 failures: more than the 5 retries
 * </pre>
 */
public class Retries {

    static final long T0 = System.currentTimeMillis();

    public static void main(String... args) {
        int failures = args.length > 0 ? Integer.parseInt(args[0]) : 3;

        // a service that fails its first subscriptions; every retry is a new subscription
        Mono<String> service = CuMono.flaky(failures, () -> "ready")
            .doOnSubscribe(s -> print("attempt"))
            .doOnError(e -> print("  " + e.getMessage()));

        // backoff: 100 ms, 200 ms, 400 ms, ... between the attempts (jitter(0): no random part, to see it clearly)
        print("== backoff, at most 5 retries");
        try {
            String value = service
                .retryWhen(Retry.backoff(5, Duration.ofMillis(100)).jitter(0))
                .block();
            print("answer: " + value);
        } catch (RuntimeException ex) {
            print("gave up: " + ex.getMessage());
        }

        // a slow service (500 ms) against a timeout of 100 ms: retry(2) tries three times, then the timeout stays
        print("== timeout, 2 retries");
        try {
            CuMono.after(Duration.ofMillis(500), () -> "slow")
                .doOnSubscribe(s -> print("attempt"))
                .timeout(Duration.ofMillis(100))
                .retry(2)
                .block();
        } catch (RuntimeException ex) {
            print("gave up: " + Exceptions.unwrap(ex).getClass().getSimpleName());
        }
    }

    static void print(String what) {
        System.out.printf("+%4d ms  %s%n", System.currentTimeMillis() - T0, what);
    }
}
