package org.krmdemo.core.time;

import java.io.Serial;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.SequencedMap;
import java.util.function.Function;

import static org.krmdemo.core.lang.ObjectProps.equalProps;

/**
 * A map with the same keys and order as an existing sequenced map, whose values are {@link LinkedParts}:
 * date-time parts that know their previous and next neighbour. A table of rows sorted by time can use it
 * to print a part (year-month, day, hours:minutes) only when it differs from the row above,
 * like the date columns of the release catalog.
 * <p>
 * To create the instance of that class - use any of factory-methods like {@link #create(SequencedMap, Function)},
 * {@link #createByEpochSeconds(SequencedMap, Function)} or {@link #createByEpochSecondsInt(SequencedMap, Function)}
 * <hr/>
 * TODO: think about making it immutable somehow
 *
 * @param <Key> a type of original map's key
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
public class LinkedDateTimePartsMap<Key> extends LinkedHashMap<Key, LinkedDateTimePartsMap.LinkedParts> {

    @Serial
    private static final long serialVersionUID = 123456789_001L;

    /**
     * Extension to {@link DateTimeParts} that allows to link date-time parts
     * with sequentially previous and next date-time parts in corresponding collection or map.
     * <hr/>
     * The term <i>linked</i> here means that for neighbour items with the same part of {@link DateTimeParts}
     * the value is not duplicated, but displayed only once (depending on linking direction).
     * A good example of how it's working is a 'Release Catalog' of this project, where the {@link LinkedParts} values
     * are displayed in the first 3 columns (one column per part), which allows the page to look more friendly
     * without the duplicated garbage.
     */
    public static class LinkedParts extends DateTimeParts {
        private LinkedParts prev;
        private LinkedParts next;

        void linkPrev(LinkedParts prev) {
            this.prev = prev;
            prev.next = this;
        }

        void linkNext(LinkedParts next) {
            this.next = next;
            next.prev = this;
        }

        LinkedParts(Instant instant) {
            super(instant);
        }

        /**
         * Allows to determine whether to display all three parts of these linked date-time parts (not used now),
         * comparing all parts of <b>the previous</b> item and this one.
         *
         * @return {@code true} if the parts of <b>the previous</b> item are the same as in this one
         */
        public boolean isTheSameAsPrev() {
            return Objects.equals(this, prev);
        }

        /**
         * Allows to determine whether to display all three parts of these linked date-time parts (not used now),
         * comparing all parts of <b>the next</b> item and this one.
         *
         * @return {@code true} if the parts of <b>the next</b> item are the same as in this one
         */
        public boolean isTheSameAsNext() {
            return Objects.equals(this, next);
        }

        /**
         * Comparing on equality on <b>the first part</b> of {@link DateTimeParts} with <b>the previous</b> linked value
         *
         * @return {@code true} if <b>the previous</b> item exists and has the same property {@link #getYearAndMonth}
         *          (and {@code false} - otherwise)
         */
        public boolean isYearAndMonthTheSameAsPrev() {
            return equalProps(this, prev, DateTimeParts::getYearAndMonth);
        }

        /**
         * Comparing on equality on <b>the first part</b> of {@link DateTimeParts} with <b>the next</b> linked value
         *
         * @return {@code true} if <b>the next</b> item exists and has the same property {@link #getYearAndMonth}
         *          (and {@code false} - otherwise)
         */
        public boolean isYearAndMonthTheSameAsNext() {
            return equalProps(this, next, DateTimeParts::getYearAndMonth);
        }

        /**
         * Comparing on equality on <b>the second part</b> of {@link DateTimeParts} with <b>the previous</b> linked value
         *
         * @return {@code true} if <b>the previous</b> item exists and has the same property {@link #getDayOfMonthAndWeek}
         *          (and {@code false} - otherwise)
         */
        public boolean isDayOfMonthAndWeekTheSameAsPrev() {
            return equalProps(this, prev, DateTimeParts::getDayOfMonthAndWeek);
        }

        /**
         * Comparing on equality on <b>the second part</b> of {@link DateTimeParts} with <b>the next</b> linked value
         *
         * @return {@code true} if <b>the next</b> item exists and has the same property {@link #getDayOfMonthAndWeek}
         *          (and {@code false} - otherwise)
         */
        public boolean isDayOfMonthAndWeekTheSameAsNext() {
            return equalProps(this, next, DateTimeParts::getDayOfMonthAndWeek);
        }

        /**
         * Comparing on equality on <b>the third part</b> of {@link DateTimeParts} with <b>the previous</b> linked value
         *
         * @return {@code true} if t<b>he previous</b> item exists and has the same property {@link #getHoursMinutes}
         *          (and {@code false} - otherwise)
         */
        public boolean isHoursMinutesTheSameAsPrev() {
            return equalProps(this, prev, DateTimeParts::getHoursMinutes);
        }

        /**
         * Comparing on equality on <b>the third part</b> of {@link DateTimeParts} with <b>the next</b> linked value
         *
         * @return {@code true} if <b>the next</b> item exists and has the same property {@link #getHoursMinutes}
         *          (and {@code false} - otherwise)
         */
        public boolean isHoursMinutesTheSameAsNext() {
            return equalProps(this, next, DateTimeParts::getHoursMinutes);
        }

        /**
         * @return the value of {@link #getYearAndMonth()} followed by dash{@code '-'}-symbol,
         *      if it's not the same as in previous item in sequence (otherwise - empty string)
         */
        public String getLinkedYearAndMonth() {
            return isYearAndMonthTheSameAsPrev() ? "" : getYearAndMonth() + "-";
        }

        /**
         * @return the value of {@link #getDayOfMonthAndWeek()}, if {@link #getLinkedYearAndMonth()} is not empty
         *      and if {@link #getDayOfMonthAndWeek()} is not the same as of the previous item in sequence
         *      (otherwise - empty string)
         */
        public String getLinkedDayOfMonthAndWeek() {
            return isYearAndMonthTheSameAsPrev() && isDayOfMonthAndWeekTheSameAsPrev() ?  "" : getDayOfMonthAndWeek();
        }

        /**
         * @return the value of {@link #getDayOfMonthAndWeek()}, if {@link #getLinkedYearAndMonth()} is not empty
         *      and if {@link #getHoursMinutes()} is not the same as of the previous item in sequence
         *      (otherwise - dash{@code '-'}-symbol instead of digits)
         */
        public String getLinkedHoursMinutes() {
            return isDayOfMonthAndWeekTheSameAsPrev() && isHoursMinutesTheSameAsPrev() ? "--:--" : getHoursMinutes();
        }

        /**
         * @return the same as inherited {@link #dump()}, but skip displaying the values of parts,
         *          if they repeat the same of the <b>previous</b> item in sequence
         */
        public String dumpLinked() {
            return String.format("%8s%8s%6s",
                this.getLinkedYearAndMonth(),
                this.getLinkedDayOfMonthAndWeek(),
                this.getLinkedHoursMinutes());
        }

        /**
         * @return the same as inherited {@link #dump()}, but skip displaying the values of parts,
         *          if they repeat the same of the <b>next</b> item in sequence
         */
        public String dumpLinkedReversed() {
            return String.format("%8s%8s%6s",
                this.isYearAndMonthTheSameAsNext() ? "" : this.getYearAndMonth() + "-",
                this.isDayOfMonthAndWeekTheSameAsNext() ? "" : this.getDayOfMonthAndWeek(),
                this.isHoursMinutesTheSameAsNext() ? "--:--" : this.getHoursMinutes());
        }
    }

    /**
     * Private-constructor to force using factory-methods
     */
    private LinkedDateTimePartsMap() {
    }

    /**
     * Builds a chronological sequence of {@link LinkedParts}s over the original sequence map,
     * where the passed {@code instantFunc} is used to extract that date-time chronological property
     *
     * @param originalMap an original map over any values that has chronological property
     * @param instantFunc a reference to getter that is used to extract that date-time chronological property
     * @return the linked-map with the same keys and sequence, but with {@link LinkedParts} as value
     * @param <Key> a type of original map's key
     * @param <Value> a type of original map's value
     */
    public static <Key, Value>
    LinkedDateTimePartsMap<Key>
    create(SequencedMap<Key,Value> originalMap, Function<Value, Instant> instantFunc) {
        LinkedDateTimePartsMap<Key> dttMap = new LinkedDateTimePartsMap<>();
        originalMap.forEach((Key key, Value value) -> {
            Instant instant = instantFunc.apply(value);
            LinkedParts parts = new LinkedParts(instant);
            if (!dttMap.isEmpty()) {
                parts.linkPrev(dttMap.lastEntry().getValue());
            }
            dttMap.putLast(key, parts);
        });
        return dttMap;
    }

    /**
     * The same as {@link #create(SequencedMap, Function)},
     * but the getter-function {@code epochSecondsFunc} extracts epoch-seconds as {@link Long}
     *
     * @param originalMap an original map over any values that has chronological property
     * @param epochSecondsFunc a reference to getter that is used to extract epoch-seconds as {@link Long}
     * @return the linked-map with the same keys and sequence, but with {@link LinkedParts} as value
     * @param <Key> a type of original map's key
     * @param <Value> a type of original map's value
     */
    public static <Key, Value>
    LinkedDateTimePartsMap<Key>
    createByEpochSeconds(SequencedMap<Key,Value> originalMap, Function<Value, Long> epochSecondsFunc) {
        Function<Value, Instant> instantFunc = (Value value) -> {
            Long epochSeconds = epochSecondsFunc.apply(value);
            return Instant.ofEpochSecond(epochSeconds);
        };
        return create(originalMap, instantFunc);
    }

    /**
     * The same as {@link #createByEpochSeconds(SequencedMap, Function)},
     * but the function that extracts epoch-seconds returns {@link Integer} (not {@link Long})
     *
     * @param originalMap an original map over any values that has chronological property
     * @param epochSecondsIntFunc a reference to getter that is used to extract epoch-seconds as {@link Integer}
     * @return the linked-map with the same keys and sequence, but with {@link LinkedParts} as value
     * @param <Key> a type of original map's key
     * @param <Value> a type of original map's value
     */
    public static <Key, Value>
    LinkedDateTimePartsMap<Key>
    createByEpochSecondsInt(SequencedMap<Key,Value> originalMap, Function<Value, Integer> epochSecondsIntFunc) {
        Function<Value, Long> epochSecondsFunc = (Value value) -> epochSecondsIntFunc.apply(value).longValue();
        return createByEpochSeconds(originalMap, epochSecondsFunc);
    }
}
