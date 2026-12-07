///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 21+
//DEPS io.github.krm-demo:core-utils:${cu.version:RELEASE}

import com.fasterxml.jackson.databind.JsonNode;
import org.krmdemo.core.reactive.CuFlux;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.nio.file.Path;

/**
 * Replays recorded events (a JSON array or JSON Lines) at the moments they happened, with core-utils.
 * The same without core-utils: TimedReplayPlain.java (see ../reactive.md).
 * <pre>
 *   jbang examples/jbang/TimedReplay.java examples/jbang/orders.jsonl            # as recorded, any order
 *   jbang examples/jbang/TimedReplay.java examples/jbang/orders.jsonl 10         # ten times faster
 *   jbang examples/jbang/TimedReplay.java big-sorted.jsonl 1 --sorted            # sorted: streamed, not held in memory
 * </pre>
 * Each event has "ts" (an ISO-8601 instant) or "delayMs" (the gap after the previous event).
 */
public class TimedReplay {

    record Event(Instant ts, Long delayMs, String type, JsonNode payload) {}

    public static void main(String... args) {
        Path file = Path.of(args.length > 0 ? args[0] : "examples/jbang/orders.jsonl");
        double speed = args.length > 1 ? Double.parseDouble(args[1]) : 1.0;
        boolean sorted = args.length > 2 && args[2].equals("--sorted");

        Flux<Event> events = CuFlux.fluxOf(file, Event.class);
        Event first = events.blockFirst();              // "ts" or "delayMs"? the first event decides
        Flux<Event> replay = first == null ? Flux.empty()
            : first.ts() == null ? CuFlux.replayByGap(events, e -> e.delayMs() == null ? null : Duration.ofMillis(e.delayMs()), speed)
            : sorted ? CuFlux.replayByTime(events, Event::ts, speed)
            : CuFlux.replayByTimeUnsorted(events, Event::ts, speed);

        long t0 = System.currentTimeMillis();
        replay.doOnNext(e -> System.out.printf("+%6d ms  %-16s %s%n",
                System.currentTimeMillis() - t0, e.type(), e.payload()))
            .blockLast();
    }
}
