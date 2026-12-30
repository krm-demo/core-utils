package org.krmdemo.core.time;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.lang.ObjectProps;
import org.krmdemo.core.time.LinkedDateTimePartsMap.LinkedParts;

import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SequencedMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * A unit-test to verify {@link CoreDateTimeUtils}, the Jackson module for {@link DateTimeParts}
 * and the comparison of neighbours in {@link LinkedDateTimePartsMap}
 */
public class CoreDateTimeUtilsTest {

    @Test
    void testSystemZoneOffset() {
        assertThat(CoreDateTimeUtils.systemZoneOffset())
            .isEqualTo(ZoneId.systemDefault().getRules().getOffset(Instant.now()));
    }

    @Test
    void testParseAnyBlank() {
        assertThat(CoreDateTimeUtils.parseAny(null)).isNull();
        assertThat(CoreDateTimeUtils.parseAny("  ")).isNull();
    }

    record Release(String version, DateTimeParts published) {
    }

    @Test
    void testJacksonModule() throws Exception {
        ObjectMapper mapper = JsonMapper.builder()
            .addModule(CoreDateTimeUtils.jacksonModuleDateTimeParts())
            .build();
        DateTimeParts parts = new DateTimeParts(Instant.parse("2026-12-03T10:15:30Z"));
        String json = mapper.writeValueAsString(new Release("1.0", parts));
        assertThat(json).isEqualTo("{\"version\":\"1.0\",\"published\":\"" + parts.dump() + "\"}");
        assertThat(mapper.readValue("{\"version\":\"1.0\",\"published\":\"2026-12-03T10:15:30Z\"}", Release.class))
            .isEqualTo(new Release("1.0", parts));
    }

    @Test
    void testEqualsAndToString() {
        DateTimeParts parts = new DateTimeParts(Instant.parse("2026-12-03T10:15:30Z"));
        assertThat(parts).isNotEqualTo("2026-12-03T10:15:30Z").isNotEqualTo(null);
        assertThat(parts).hasToString(parts.dump());
    }

    @Test
    void testSameAsNeighbours() {
        SequencedMap<String, Long> events = new LinkedHashMap<>();
        events.put("first", 1_000L);
        events.put("again", 1_000L);
        events.put("later", 2_000_000L);
        LinkedDateTimePartsMap<String> linked = LinkedDateTimePartsMap.createByEpochSeconds(events, seconds -> seconds);
        List<LinkedParts> parts = List.copyOf(linked.values());
        assertThat(parts.get(0).isTheSameAsPrev()).isFalse();
        assertThat(parts.get(0).isTheSameAsNext()).isTrue();
        assertThat(parts.get(1).isTheSameAsPrev()).isTrue();
        assertThat(parts.get(1).isTheSameAsNext()).isFalse();
        assertThat(parts.get(2).isTheSameAsNext()).as("the last one has no next").isFalse();
        assertThat(linked.keySet()).containsExactly("first", "again", "later");
    }

    @Test
    void testCreationIsProhibited() {
        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> ObjectProps.newInstance(CoreDateTimeUtils.class))
            .withMessage("Cannot instantiate utility-class org.krmdemo.core.time.CoreDateTimeUtils");
    }
}
