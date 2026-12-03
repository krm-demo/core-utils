package org.krmdemo.core.time;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A moment in time split into <b>three parts</b> that read well in chronological lists and tables:
 * <ol>
 *     <li><b>year and month</b> &mdash; {@code "2025-10"}</li>
 *     <li><b>day of month and day of week</b> &mdash; {@code "15 (Wed)"}</li>
 *     <li><b>hours and minutes</b> &mdash; {@code "06:03"}</li>
 * </ol>
 * Each part can be shown in its own column, so a list of events sorted by time stays easy to scan
 * (see {@link LinkedDateTimePartsMap}, which hides a part when it repeats the previous row).
 * Together the parts give the <i>parts format</i> {@code "2025-10-15 (Wed) 06:03"} returned by {@link #dump()}
 * and parsed back by {@link CoreDateTimeUtils#parseParts(String)}.
 * The class is a small wrapper over a {@link LocalDateTime} in UTC; seconds are kept but not shown.
 * <hr/>
 * For a date-time that could be received from terminal in following way <pre>{@code
 *     ...> date -u
 *     Wed Oct 15 06:03:38 UTC 2025}</pre>
 * the properties of this class will be:
 * <table>
 *     <tr><th>method</th><th>value</th></tr>
 *     <tr><td>{@link #getYearAndMonth()}</td><td>{@code "2025-10"}</td></tr>
 *     <tr><td>{@link #getDayOfMonthAndWeek()}</td><td>{@code "15 (Wed)"}</td></tr>
 *     <tr><td>{@link #getHoursMinutes()}</td><td>{@code "06:03"}</td></tr>
 *     <tr><td>{@link #dumpNoWeek()}</td><td>{@code "2025-10-15 06:03"}</td></tr>
 *     <tr><td>{@link #dump()}</td><td>{@code "2025-10-15 (Wed) 06:03"}</td></tr>
 * </table>
 * <hr/>
 * As far as <b>{@code git}</b>-repository provides the commit-time in UTC time-zone - this class also represents
 * all its parts in the UTC time-zone and day of week corresponds to {@link Locale#US}
 * ({@code Mon}, {@code Tue}, {@code Wed}, {@code Thu}, {@code Fri}, {@code Sat}, {@code Sun}) by default.
 */
@JsonPropertyOrder({
    "year", "month", "dayOfMonth", "dayOfWeek", "hours", "minutes", "epochSeconds"
})
public class DateTimeParts {

    private final LocalDateTime localDateTimeUTC;

    /**
     * @param epochSeconds the number of seconds from the epoch of {@code 1970-01-01T00:00:00Z}
     */
    public DateTimeParts(long epochSeconds) {
        this(epochSeconds, 0);
    }

    /**
     * @param epochSeconds the number of seconds from the epoch of {@code 1970-01-01T00:00:00Z}
     * @param nanoOfSecond the nanosecond within the second, from 0 to 999,999,999
     */
    public DateTimeParts(long epochSeconds, int nanoOfSecond) {
        this(LocalDateTime.ofEpochSecond(epochSeconds, nanoOfSecond, ZoneOffset.UTC));
    }

    /**
     * @param instant a standard representation of date-time instant in Java as {@link Instant}
     */
    public DateTimeParts(Instant instant) {
        this(LocalDateTime.ofInstant(instant, ZoneOffset.UTC));
    }

    /**
     * @param localDateTimeUTC a date-time in {@link ZoneOffset#UTC} time-zone as {@link LocalDateTime}
     */
    public DateTimeParts(LocalDateTime localDateTimeUTC) {
        this.localDateTimeUTC = Objects.requireNonNull(localDateTimeUTC)
            .withSecond(0)
            .withNano(0);
    }

    /**
     * This provider could be helpful in unit-tests that allows to avoid an unnecessary mocking
     */
    public static Supplier<Instant> NOW_PROVIDER = Instant::now;

    /**
     * The default format of the day of the week is English USA three letters
     * (like {@code Mon}, {@code Tue}, {@code Wed}, {@code Thu}, {@code Fri}, {@code Sat}, {@code Sun})
     */
    public static Supplier<TextStyle> DAY_OF_WEEK__TEXT_STYLE = () -> TextStyle.SHORT;

    /**
     * The default names of days of the week correspond to English USA locale ({@link Locale#US})
     */
    public static Supplier<Locale> DAY_OF_WEEK__LOCALE = () -> Locale.US;

    /**
     * @return an instance of {@link DateTimeParts} that corresponds to current date-time
     */
    public static DateTimeParts now() {
        return new DateTimeParts(NOW_PROVIDER.get());
    }

    /**
     * Getting the number of seconds from the epoch of {@code 1970-01-01T00:00:00Z}
     * according to underlying value of {@link #getLocalDateTime()}.
     *
     * @return the number of seconds from the epoch of {@code 1970-01-01T00:00:00Z}.
     */
    public long getEpochSeconds() {
        return localDateTimeUTC.toEpochSecond(ZoneOffset.UTC);
    }

    /**
     * Getting the underlying value of standard {@link LocalDateTime} from JDK
     *
     * @return underlying value of standard {@link LocalDateTime} from JDK
     */
    @JsonIgnore
    public LocalDateTime getLocalDateTime() {
        return localDateTimeUTC;
    }

    /**
     * Getting the value of year
     *
     * @return integer value of year
     */
    public int getYear() {
        return localDateTimeUTC.getYear();
    }

    /**
     * Getting the value of month as enumeration {@link Month}
     *
     * @return a value of month as enumeration {@link Month}
     */
    public Month getMonth() {
        return localDateTimeUTC.getMonth();
    }

    /**
     * @return <b>the first part</b> (year and month) that contains dash-separated
     *          {@link #getYear() year} and {@link #getMonth() month}
     */
    @JsonIgnore
    public String getYearAndMonth() {
        return String.format("%04d-%02d", this.getYear(), this.getMonth().getValue());
    }

    /**
     * @return an ordinal number of day within the month (from {@code 1} to {@code 31})
     */
    public int getDayOfMonth() {
        return localDateTimeUTC.getDayOfMonth();
    }

    /**
     * @return a day of week as enumartion {@link DayOfWeek}
     */
    public DayOfWeek getDayOfWeek() {
        return localDateTimeUTC.getDayOfWeek();
    }

    /**
     * @return <b>the second part</b> (day of month and week) that contains {@link #getDayOfMonth()} the day of month}
     *          and {@link #getDayOfWeek() the day of week as 3-letters acronym}
     *          in a format described in the declaration of {@link DateTimeParts}
     */
    @JsonIgnore
    public String getDayOfMonthAndWeek() {
        String dayOfWeekStr = this.getDayOfWeek().getDisplayName(
            DAY_OF_WEEK__TEXT_STYLE.get(),
            DAY_OF_WEEK__LOCALE.get()
        );
        return String.format("%02d (%s)", this.getDayOfMonth(), dayOfWeekStr);
    }

    /**
     * @return a value of <i>hours</i> in the half-open range {@code [0..24)}
     */
    public int getHours() {
        return localDateTimeUTC.getHour();
    }

    /**
     * @return a value of <i>minutes</i> in the half-open range {@code [0..60)}
     */
    public int getMinutes() {
        return localDateTimeUTC.getMinute();
    }

    /**
     * @return <b>the third part</b> (hours and minutes) that contains colon{@code ':'}-separated
     *          {@link #getHours() hours} and {@link #getMinutes() minutes}
     */
    @JsonIgnore
    public String getHoursMinutes() {
        return String.format("%02d:%02d", this.getHours(), this.getMinutes());
    }

    /**
     * @return concatenation of 3 parts: <pre>
     * {@link #getYearAndMonth() yearAndMonth}{@link #getDayOfMonthAndWeek() '-'dayOfMonthAndWeek}{@link #getHoursMinutes() ' 'hoursMinutes}
     * </pre>
     */
    public String dump() {
        return String.format("%s-%s %s", getYearAndMonth(), getDayOfMonthAndWeek(), getHoursMinutes());
    }

    /**
     * @return the same as {@link #dump()}, but without day of week:<pre>
     * {@link #getYearAndMonth() yearAndMonth}{@link #getDayOfMonth() '-'dayOfMonth}{@link #getHoursMinutes() ' 'hoursMinutes}
     * </pre>
     */
    public String dumpNoWeek() {
        return String.format("%s-%02d %s", getYearAndMonth(), getDayOfMonth(), getHoursMinutes());
    }

    /**
     * @return string-representation of corresponding {@link Instant} in format like {@code 2007-12-03T10:15:30.00Z}.
     * @see DateTimeFormatter#ISO_INSTANT ISO_INSTANT
     */
    public String dumpIsoInstant() {
        return "" + Instant.ofEpochSecond(this.getEpochSeconds());
    }

    @Override
    public boolean equals(Object thatObj) {
        if (thatObj instanceof DateTimeParts that) {
            return this.localDateTimeUTC.equals(that.localDateTimeUTC);
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return this.localDateTimeUTC.hashCode();
    }

    @Override
    public String toString() {
        return this.dump();
    }
}
