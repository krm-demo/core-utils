package org.krmdemo.examples;

import org.junit.jupiter.api.Test;
import org.krmdemo.core.reactive.CuFlux;
import org.krmdemo.core.reactive.CuMono;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Reactor helpers: {@code skills/core-utils/references/reactor.md} */
class ReactorExamples extends SkillExample {

    @Test
    void replay() throws Exception {
        // region replay
        Path file = Files.createTempDirectory("replay").resolve("events.jsonl");   // a Path, not a File
        Files.writeString(file, """
            {"ts": "2026-12-29T10:00:00Z", "type": "login"}
            {"ts": "2026-12-29T10:00:01Z", "type": "click"}
            {"ts": "2026-12-29T10:00:02Z", "type": "logout"}
            """);
        record Event(Instant ts, String type) {}
        Flux<Event> recorded = CuFlux.fluxOf(file, Event.class);              // JSON Lines or a JSON array, lazily
        Flux<Event> replay = CuFlux.replayByTime(recorded, Event::ts, 10.0);  // 10 times faster than recorded
        replay.elapsed()                                                      // milliseconds since the previous one
            .doOnNext(t -> System.out.println(t.getT2().type() + " after ~" + Math.round(t.getT1() / 100.0) * 100 + " ms"))
            .blockLast();                                                     // wait until the last one
        // endregion
        assertThat(out()).isEqualTo("login after ~0 ms\nclick after ~100 ms\nlogout after ~100 ms\n");
        assertThat(out()).contains("click after ~100 ms", "logout after ~100 ms");
    }

    @Test
    void mono() {
        // region mono
        Mono<String> later = CuMono.after(Duration.ofMillis(50), () -> "done");   // a value after a delay
        Mono<String> flaky = CuMono.flaky(2, () -> "ok").retry(2);                // fails twice, then works: for tests
        System.out.println(later.block() + " " + flaky.block());
        // endregion
        assertThat(out()).isEqualTo("done ok\n");
    }
}
