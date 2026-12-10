package org.krmdemo.core.time;

import org.krmdemo.cu.CU;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Parsing of date-time values in the forms that logs and JSON carry (an ISO instant, epoch seconds, the parts of
 * {@link DateTimeParts}, any of them), the zone offset of the system, and a Jackson module for {@link DateTimeParts}.
 * <p>Source: {@cu.src} &middot; tests: {@cu.tested}</p>
 */
@CU
public class CoreDateTimeUtils {

    /**
     * Gets the current value of {@link ZoneOffset}, which depends on system settings of operational system
     * and on the current time (because of <a href="https://en.wikipedia.org/wiki/Daylight_saving_time">daylight saving time</a>).
     *
     * @return the current value of {@link ZoneOffset}
     */
    public static ZoneOffset systemZoneOffset() {
        return ZoneId.systemDefault().getRules().getOffset(Instant.now());
    }

    /**
     * Transform the string-representation of {@link Instant}
     * in {@link DateTimeFormatter#ISO_INSTANT ISO_INSTANT}-format
     * into {@link DateTimeParts}
     *
     * @param instantStr string-representation of {@link Instant} in format like {@code 2007-12-03T10:15:30.00Z}.
     * @return the instance of {@link DateTimeParts}
     * @throws IllegalArgumentException in case of {@code null}, blank or any invalid string
     *
     * @see Instant#parse(CharSequence)
     */
    public static DateTimeParts parseIsoInstant(String instantStr) {
        return new DateTimeParts(Instant.parse(instantStr));
    }

    /**
     * Transform the string-representation of epoch-seconds into {@link DateTimeParts}
     *
     * @param epochSecondsStr string-representation of epoch-seconds (that is a standard {@code long})
     * @return the instance of {@link DateTimeParts}
     * @throws IllegalArgumentException in case of {@code null}, blank or any invalid string
     */
    public static DateTimeParts parseEpochSeconds(String epochSecondsStr) {
        long epochSeconds = Long.parseLong(epochSecondsStr);
        return new DateTimeParts(epochSeconds);
    }

    /**
     * Parse the result of {@link DateTimeParts#dump()} or {@link DateTimeParts#dumpNoWeek()}
     * back to original instance of {@link DateTimeParts}.
     *
     * @param dateTimeStr the string with data-time in format {@value #PARTS_FORMAT_PATTERN}
     * @return the instance of {@link DateTimeParts}
     * @throws IllegalArgumentException in case of {@code null}, blank or any invalid string
     */
    public static DateTimeParts parseParts(String dateTimeStr) {
        LocalDateTime localDateTimeUTC = LocalDateTime.parse(dateTimeStr, PARTS_FORMATTER);
        return new DateTimeParts(localDateTimeUTC);
    }

    private static final String PARTS_FORMAT_PATTERN = "yyyy-MM-dd ['('EEE') ']HH:mm";
    private static final DateTimeFormatter PARTS_FORMATTER = DateTimeFormatter.ofPattern(PARTS_FORMAT_PATTERN);

    /**
     * Performs the subsequent attempts to parse the passed string {@code dateTimeStr} with:<ul>
     *     <li>{@link #parseIsoInstant(String)}</li>
     *     <li>{@link #parseEpochSeconds(String)}</li>
     *     <li>{@link #parseParts(String)}</li>
     * </ul>
     * ... and returns either an instance of {@link DateTimeParts} or {@code null} if the input string is blank.
     *
     * @param dateTimeStr the string in any supported formats (ISO_INSTANT, epoch-seconds or the parts format of {@link DateTimeParts#dump()})
     * @return the instance of {@link DateTimeParts}
     * @throws IllegalArgumentException in case of the passed string is not blank and could not be parsed
     */
    public static DateTimeParts parseAny(String dateTimeStr) {
        if (StringUtils.isBlank(dateTimeStr)) {
            return null;
        }
        return parseFuncChain.stream()
            .map(optFunc -> optFunc.apply(dateTimeStr))
            .flatMap(Optional::stream)
            .findFirst().orElseThrow(() ->
                new IllegalArgumentException(String.format(
                    "could not parse the string '%s' as DateTimeParts with any of supported ways", dateTimeStr)
            ));
    }

    private static final List<Function<String, Optional<DateTimeParts>>> parseFuncChain = List.of(
        parseOptional(CoreDateTimeUtils::parseIsoInstant),
        parseOptional(CoreDateTimeUtils::parseEpochSeconds),
        parseOptional(CoreDateTimeUtils::parseParts)
    );

    private static
    Function<String, Optional<DateTimeParts>>
    parseOptional(Function<String, DateTimeParts> parseFunc) {
        return str -> {
            try {
                return Optional.of(parseFunc.apply(str));
            } catch (Exception _ignored) {
                return Optional.empty();
            }
        };
    }

    /**
     * Jackson-Deserializer for {@link DateTimeParts}: any string that {@link #parseAny(String)} accepts
     */
    public static final JsonDeserializer<DateTimeParts> DATE_TIME_PARTS_DESERIALIZER = new StdDeserializer<>(DateTimeParts.class) {
        @Override
        public DateTimeParts deserialize(JsonParser parser, DeserializationContext ctxt) throws IOException {
            return parseAny(parser.getText());
        }
    };

    /**
     * Jackson-Serializer for {@link DateTimeParts}: the string of {@link DateTimeParts#dump()}
     */
    public static final JsonSerializer<DateTimeParts> DATE_TIME_PARTS_SERIALIZER = new StdSerializer<>(DateTimeParts.class) {
        @Override
        public void serialize(DateTimeParts parts, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            gen.writeString(parts.dump());
        }
    };

    /**
     * Custom Jackson-Module that provides serialization and deserialization for {@link DateTimeParts},
     * which is useful to register in {@link com.fasterxml.jackson.databind.ObjectMapper ObjectMapper}
     *
     * @return an instance of {@link SimpleModule} that provides serialization and deserialization for {@link DateTimeParts}
     */
    public static SimpleModule jacksonModuleDateTimeParts() {
        SimpleModule jacksonModule = new SimpleModule();
        jacksonModule.addDeserializer(DateTimeParts.class, DATE_TIME_PARTS_DESERIALIZER);
        jacksonModule.addSerializer(DATE_TIME_PARTS_SERIALIZER);
        return jacksonModule;
    }

    private CoreDateTimeUtils() {
        // prohibit the creation of utility-class instance
        throw new UnsupportedOperationException("Cannot instantiate utility-class " + getClass().getName());
    }
}
