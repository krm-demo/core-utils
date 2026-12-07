package org.krmdemo.core.reactive;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * A unit-test to verify the utility-class {@link CuFlux}; its regions are shown in the JavaDoc of {@link CuFlux}.
 */
class CuFluxTest {

    /** a recorded item with its absolute time */
    record Tick(Instant ts, String name) {}

    /** a recorded item with its gap after the previous one */
    record Step(long delayMs, String name) {}

    static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    /** the replay as "elapsed milliseconds since the previous item, name", measured on the virtual clock */
    static Flux<String> elapsed(Flux<Tick> replay) {
        return replay.elapsed().map(t -> t.getT1() + "ms " + t.getT2().name());
    }

    // ------------------------------------------------------------------------------- fluxOf

    @Test
    void fluxOf_jsonLines(@TempDir Path dir) throws IOException {
        // @start region="flux-of"
        Path file = Files.writeString(dir.resolve("ticks.jsonl"), """
            {"ts":"2026-12-07T10:00:00Z","name":"a"}
            {"ts":"2026-12-07T10:00:00.5Z","name":"b"}
            """);
        Flux<Tick> ticks = CuFlux.fluxOf(file, Tick.class);    // nothing is read yet: a Flux is lazy
        assertThat(ticks.map(Tick::name).collectList().block()).containsExactly("a", "b");
        // @end
    }

    @Test
    void fluxOf_jsonArray(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("ticks.json"), """
            [ {"ts":"2026-12-07T10:00:00Z","name":"a"}, {"ts":"2026-12-07T10:00:01Z","name":"b"} ]
            """);
        StepVerifier.create(CuFlux.fluxOf(file, Tick.class).map(Tick::name))
            .expectNext("a", "b")
            .verifyComplete();
    }

    @Test
    void fluxOf_missingFile(@TempDir Path dir) {
        StepVerifier.create(CuFlux.fluxOf(dir.resolve("no-such.jsonl"), Tick.class))
            .verifyError(UncheckedIOException.class);
    }

    @Test
    void fluxOf_replayFromFile(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("ticks.jsonl"), """
            {"ts":"2026-12-07T10:00:00.2Z","name":"b"}
            {"ts":"2026-12-07T10:00:00Z","name":"a"}
            """);
        // real time, 100 times faster: 2 ms
        Flux<String> names = CuFlux.replayByTimeUnsorted(CuFlux.fluxOf(file, Tick.class), Tick::ts, 100).map(Tick::name);
        assertThat(names.collectList().block(Duration.ofSeconds(10))).containsExactly("a", "b");
    }

    // ------------------------------------------------------------------------------- replayByTime

    @Test
    void replayByTime_asRecorded() {
        // @start region="replay-by-time"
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
        // @end
    }

    @Test
    void replayByTime_tenTimesFaster() {
        Flux<Tick> recorded = Flux.just(new Tick(T0, "a"), new Tick(T0.plusMillis(500), "b"), new Tick(T0.plusSeconds(3), "c"));
        StepVerifier.withVirtualTime(() -> elapsed(CuFlux.replayByTime(recorded, Tick::ts, 10)))
            .thenAwait(Duration.ofHours(1))
            .expectNext("0ms a", "50ms b", "250ms c")
            .verifyComplete();
    }

    @Test
    void replayByTime_earlierItemAtOnce() {
        Flux<Tick> recorded = Flux.just(new Tick(T0, "a"), new Tick(T0.plusSeconds(2), "b"), new Tick(T0.plusSeconds(1), "c"));
        StepVerifier.withVirtualTime(() -> elapsed(CuFlux.replayByTime(recorded, Tick::ts, 1)))
            .thenAwait(Duration.ofHours(1))
            .expectNext("0ms a", "2000ms b", "0ms c")
            .verifyComplete();
    }

    @Test
    void replayByTime_empty() {
        StepVerifier.withVirtualTime(() -> CuFlux.replayByTime(Flux.<Tick>empty(), Tick::ts, 1))
            .verifyComplete();
    }

    @Test
    void replayByTime_invalidSpeed() {
        assertThatIllegalArgumentException().isThrownBy(() -> CuFlux.replayByTime(Flux.<Tick>empty(), Tick::ts, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> CuFlux.replayByTime(Flux.<Tick>empty(), Tick::ts, -1));
        assertThatIllegalArgumentException().isThrownBy(() -> CuFlux.replayByTime(Flux.<Tick>empty(), Tick::ts, Double.NaN));
        assertThatIllegalArgumentException().isThrownBy(() -> CuFlux.replayByGap(Flux.<Step>empty(), s -> Duration.ZERO, 0));
    }

    // ------------------------------------------------------------------------------- replayByTimeUnsorted

    @Test
    void replayByTimeUnsorted_shuffled() {
        // @start region="replay-unsorted"
        Flux<Tick> shuffled = Flux.just(
            new Tick(T0.plusSeconds(3), "c"),
            new Tick(T0, "a"),
            new Tick(T0.plusMillis(500), "b"));

        StepVerifier.withVirtualTime(() -> CuFlux.replayByTimeUnsorted(shuffled, Tick::ts, 1.0)
                .elapsed().map(t -> t.getT1() + "ms " + t.getT2().name()))
            .thenAwait(Duration.ofHours(1))
            .expectNext("0ms a", "500ms b", "2500ms c")
            .verifyComplete();
        // @end
    }

    // ------------------------------------------------------------------------------- replayByGap

    @Test
    void replayByGap_relative() {
        // @start region="replay-by-gap"
        Flux<Step> recorded = Flux.just(new Step(100, "a"), new Step(0, "b"), new Step(400, "c"));

        StepVerifier.withVirtualTime(() -> CuFlux.replayByGap(recorded, s -> Duration.ofMillis(s.delayMs()), 1.0)
                .elapsed().map(t -> t.getT1() + "ms " + t.getT2().name()))
            .thenAwait(Duration.ofHours(1))
            .expectNext("100ms a", "0ms b", "400ms c")
            .verifyComplete();
        // @end
    }

    @Test
    void replayByGap_twiceFasterAndNullGap() {
        Flux<Step> recorded = Flux.just(new Step(100, "a"), new Step(400, "b"));
        StepVerifier.withVirtualTime(() -> CuFlux.replayByGap(recorded,
                    s -> s.name().equals("a") ? null : Duration.ofMillis(s.delayMs()), 2)
                .elapsed().map(t -> t.getT1() + "ms " + t.getT2().name()))
            .thenAwait(Duration.ofHours(1))
            .expectNext("0ms a", "200ms b")
            .verifyComplete();
    }
}
