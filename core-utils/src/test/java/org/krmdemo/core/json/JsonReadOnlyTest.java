package org.krmdemo.core.json;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import org.junit.jupiter.api.Test;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.core.time.CoreDateTimeUtils;
import org.krmdemo.core.time.DateTimeParts;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link JsonReadOnly} and {@link DumpUtils#dumpAsJsonString(Object)}: what Jackson writes but cannot read back is
 * left out, and everything else comes back equal.
 */
class JsonReadOnlyTest {

    /** a record with derived properties, as the owner described: a duration as text, a flag */
    record Task(String name, Duration duration, LocalDateTime started) {
        public String getDurationText() {
            return duration.toMinutes() + " min " + duration.toSecondsPart() + " sec";
        }

        public boolean isHasEvents() {
            return name.startsWith("event");
        }

        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        public int priority() {
            return 3;
        }

        @JsonIgnore
        public String getSecret() {
            return "never written";
        }
    }

    /** a bean: a setter, a field behind a getter (Jackson writes it through the field), a derived getter */
    static class Account {
        private String id;
        private long balance;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public long getBalance() {
            return balance;
        }

        public boolean isHasBalance() {
            return balance != 0;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Account that && Objects.equals(id, that.id) && balance == that.balance;
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, balance);
        }
    }

    /** Lombok: a value with a builder that Jackson uses to read it */
    @Value
    @Builder
    @Jacksonized
    static class Order {
        String number;
        List<Task> tasks;

        public int getTaskCount() {
            return tasks.size();
        }
    }

    /** its own deserializer: Jackson cannot know what it reads, so nothing is read-only */
    @JsonDeserialize(using = Point.Reader.class)
    record Point(int x, int y) {
        public double getLength() {
            return Math.hypot(x, y);
        }

        static class Reader extends JsonDeserializer<Point> {
            @Override
            public Point deserialize(JsonParser parser, DeserializationContext context) throws IOException {
                Map<?, ?> map = parser.readValueAs(Map.class);
                return new Point((Integer) map.get("x"), (Integer) map.get("y"));
            }
        }
    }

    /** a @JsonAnySetter reads any name, so nothing is read-only */
    static class Bag {
        private final Map<String, Object> items = new LinkedHashMap<>();

        public String getSize() {
            return String.valueOf(items.size());
        }

        @JsonAnySetter
        public void put(String name, Object value) {
            items.put(name, value);
        }
    }

    final JsonReadOnly readOnly = CuJson.READ_ONLY;

    @Test
    void theNamesJacksonCannotReadBack() {
        assertThat(readOnly.propertiesOf(Task.class)).containsExactly("durationText", "hasEvents", "priority");
        assertThat(readOnly.propertiesOf(Account.class)).containsExactly("hasBalance");
        assertThat(readOnly.propertiesOf(Order.class)).containsExactly("taskCount");
        assertThat(readOnly.propertiesOf(Point.class)).isEmpty();
        assertThat(readOnly.propertiesOf(Bag.class)).isEmpty();
        assertThat(readOnly.propertiesOf(String.class)).isEmpty();
        assertThat(readOnly.propertiesOf(Map.class)).isEmpty();
    }

    @Test
    void aRecord() {
        Task task = new Task("build", Duration.ofSeconds(83), LocalDateTime.of(2026, 12, 7, 10, 30));
        String json = DumpUtils.dumpAsJsonString(task);
        assertThat(json).startsWith("{\"name\":\"build\",\"duration\":").endsWith(",\"started\":\"2026-12-07T10:30:00\"}")
            .doesNotContain("durationText", "hasEvents", "priority", "secret", " ");
        assertThat(CuJson.jsonValueFromString(json, Task.class)).isEqualTo(task);
        // the dump to read with eyes keeps them all (but @JsonIgnore)
        assertThat(DumpUtils.dumpAsJsonTxt(task))
            .contains("\"durationText\": \"1 min 23 sec\"", "\"hasEvents\": false", "\"priority\": 3")
            .doesNotContain("secret");
    }

    @Test
    void aBean() {
        Account account = new Account();
        account.setId("A-1");
        account.balance = 250;
        String json = DumpUtils.dumpAsJsonString(account);
        assertThat(json).isEqualTo("{\"id\":\"A-1\",\"balance\":250}");
        assertThat(CuJson.jsonValueFromString(json, Account.class)).isEqualTo(account);
    }

    @Test
    void aLombokBuilderWithRecordsInside() {
        Order order = Order.builder().number("N-7").tasks(List.of(
            new Task("compile", Duration.ofSeconds(5), LocalDateTime.of(2026, 1, 2, 3, 4)),
            new Task("event-log", Duration.ofMinutes(2), LocalDateTime.of(2026, 1, 2, 3, 9)))).build();
        String json = DumpUtils.dumpAsJsonString(order);
        assertThat(json).doesNotContain("taskCount", "durationText", "hasEvents", "priority", " ", "\n");
        assertThat(CuJson.jsonValueFromString(json, Order.class)).isEqualTo(order);
    }

    @Test
    void itsOwnDeserializerKeepsEverything() {
        String json = DumpUtils.dumpAsJsonString(new Point(3, 4));
        assertThat(json).isEqualTo("{\"x\":3,\"y\":4,\"length\":5.0}");
        assertThat(CuJson.jsonValueFromString(json, Point.class)).isEqualTo(new Point(3, 4));
    }

    @Test
    void dateTimePartsComeBack() {
        DateTimeParts parts = CoreDateTimeUtils.parseIsoInstant("2026-12-07T10:30:00Z");
        String json = DumpUtils.dumpAsJsonString(parts);
        assertThat(CuJson.jsonValueFromString(json, DateTimeParts.class)).isEqualTo(parts);
    }

    @Test
    void mapsListsAndTreesAsTheyAre() {
        assertThat(DumpUtils.dumpAsJsonString(Map.of("a", List.of(1, 2)))).isEqualTo("{\"a\":[1,2]}");
        assertThat(DumpUtils.dumpAsJsonString(CuJson.jsonTreeFromString("{ \"b\" : [ true ] }")))
            .isEqualTo("{\"b\":[true]}");
        assertThat(DumpUtils.dumpAsJsonString(null)).isEqualTo("null");
    }
}
