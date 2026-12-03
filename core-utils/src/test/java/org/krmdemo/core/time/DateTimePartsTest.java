package org.krmdemo.core.time;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.krmdemo.core.time.CoreDateTimeUtils.parseAny;
import static org.krmdemo.core.time.CoreDateTimeUtils.parseEpochSeconds;
import static org.krmdemo.core.time.CoreDateTimeUtils.parseIsoInstant;
import static org.krmdemo.core.time.CoreDateTimeUtils.parseParts;
import static org.krmdemo.core.dump.DumpUtils.dumpAsJsonTxt;

/**
 * A unit-test for {@link DateTimeParts}
 */
public class DateTimePartsTest {

    final DateTimeParts partsNow = DateTimeParts.now();

    @Test
    void testAgainst_DateTimeFormatter() {
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd (EEE) HH:mm");
        assertThat(partsNow.dump()).isEqualTo(dtf.format(partsNow.getLocalDateTime()));
        DateTimeFormatter dtfNoWeek = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        assertThat(partsNow.dumpNoWeek()).isEqualTo(dtfNoWeek.format(partsNow.getLocalDateTime()));
    }

    @Test
    void testAgainst_String_format() {
        LocalDateTime ldt = partsNow.getLocalDateTime();
//        System.out.printf("date: %tY-%tm-%td;%n", ldt, ldt, ldt);
//        System.out.printf("day of week: '%ta';%n", ldt);
//        System.out.printf("time: %tH:%tM:%tS;%n", ldt, ldt, ldt);
        assertThat(partsNow.dump()).isEqualTo(
            String.format("%1$tY-%1$tm-%1$td (%1$ta) %1$tH:%1$tM", ldt)
        );
        assertThat(partsNow.dumpNoWeek()).isEqualTo(
            String.format("%1$tY-%1$tm-%1$td %1$tH:%1$tM", ldt)
        );
    }

    @Test
    void testIgnoreSeconds() {
        DateTimeParts dttNow_zeroSec = new DateTimeParts(partsNow.getLocalDateTime().withSecond(0));
        DateTimeParts dttNow_twelveSec = new DateTimeParts(partsNow.getLocalDateTime().withSecond(12));
        DateTimeParts dttNow_fortySec = new DateTimeParts(partsNow.getLocalDateTime().withSecond(40));
        assertThat(dttNow_zeroSec.getLocalDateTime().getSecond()).isZero();
        assertThat(dttNow_twelveSec.getLocalDateTime().getSecond()).isZero();
        assertThat(dttNow_fortySec.getLocalDateTime().getSecond()).isZero();
        assertThat(partsNow.dump()).isEqualTo(dttNow_zeroSec.dump());
        assertThat(partsNow.dump()).isEqualTo(dttNow_twelveSec.dump());
        assertThat(partsNow.dump()).isEqualTo(dttNow_fortySec.dump());
    }

    @Test
    void testParseEpochSeconds() {
        DateTimeParts partsParsed = parseEpochSeconds("" + partsNow.getEpochSeconds());
        assertThat(partsParsed.getLocalDateTime()).isEqualTo(partsNow.getLocalDateTime());
        assertThat(partsParsed).isEqualTo(partsNow);
    }

    @Test
    void testParseParts() {
        DateTimeParts partsParsed = parseParts(partsNow.dump());
        DateTimeParts partsParsedNoWeek = parseParts(partsNow.dumpNoWeek());
        assertThat(partsParsed).isEqualTo(partsNow);
        assertThat(partsParsedNoWeek).isEqualTo(partsNow);
    }

    @Test
    void testParseIsoInstant() {
        DateTimeParts partsParsed = parseIsoInstant(partsNow.dumpIsoInstant());
        assertThat(partsParsed).isEqualTo(partsNow);
    }

    @Test
    void testParseAny() {
        List<String> dttNowStrList = Stream.of(
            partsNow.dump(),
            partsNow.dumpNoWeek(),
            "" + partsNow.getEpochSeconds(),
            partsNow.dumpIsoInstant()
        ).toList();
        List<DateTimeParts> dttNowList = dttNowStrList.stream()
            .map(CoreDateTimeUtils::parseAny)
            .toList();
        assertThat(dttNowList).hasSize(dttNowStrList.size());
        Set<DateTimeParts> dttNowHashSet = new HashSet<>(dttNowList);
        assertThat(dttNowHashSet).hasSize(1).containsExactly(partsNow);

        assertThatIllegalArgumentException().isThrownBy(
            () -> parseAny("la-la-la")
        ).withMessage("could not parse the string 'la-la-la' as DateTimeParts with any of supported ways");
    }
}
