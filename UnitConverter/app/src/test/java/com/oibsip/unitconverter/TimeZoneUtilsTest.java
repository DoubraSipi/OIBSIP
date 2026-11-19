package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;

public class TimeZoneUtilsTest {

    private Locale originalLocale;

    @Before
    public void useStableLocale() {
        originalLocale = Locale.getDefault();
        Locale.setDefault(Locale.US);
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(originalLocale);
    }

    @Test
    public void offsetFormatting() {
        assertEquals("UTC+00:00", TimeZoneUtils.formatOffset(ZoneOffset.UTC));
        assertEquals("UTC+05:30", TimeZoneUtils.formatOffset(ZoneOffset.ofHoursMinutes(5, 30)));
        assertEquals("UTC-03:00", TimeZoneUtils.formatOffset(ZoneOffset.ofHours(-3)));
        assertEquals("UTC+14:00", TimeZoneUtils.formatOffset(ZoneOffset.ofHours(14)));
        assertEquals("UTC-11:00", TimeZoneUtils.formatOffset(ZoneOffset.ofHours(-11)));
        assertEquals("UTC+05:41:03", TimeZoneUtils.formatOffset(ZoneOffset.ofTotalSeconds(20463)));
        assertEquals("UTC-00:44:30", TimeZoneUtils.formatOffset(ZoneOffset.ofTotalSeconds(-2670)));
    }

    @Test
    public void fixedOffsetZoneReportsNoDst() {
        ZonedDateTime utc = ZonedDateTime.of(
                LocalDateTime.of(2024, 6, 15, 12, 0), ZoneId.of("UTC"));
        assertEquals("UTC+00:00 · No DST", TimeZoneUtils.offsetAndDst(utc));

        // Region-based zones without current DST still report "DST inactive" because
        // their rules are not flagged as fixed offsets.
        ZonedDateTime kolkata = ZonedDateTime.of(
                LocalDateTime.of(2024, 6, 15, 12, 0), ZoneId.of("Asia/Kolkata"));
        assertEquals("UTC+05:30 · DST inactive", TimeZoneUtils.offsetAndDst(kolkata));
    }

    @Test
    public void newYorkDstTransitions() {
        ZonedDateTime winter = ZonedDateTime.of(
                LocalDateTime.of(2024, 1, 15, 12, 0), ZoneId.of("America/New_York"));
        ZonedDateTime summer = ZonedDateTime.of(
                LocalDateTime.of(2024, 7, 15, 12, 0), ZoneId.of("America/New_York"));

        assertEquals("UTC-05:00 · DST inactive", TimeZoneUtils.offsetAndDst(winter));
        assertEquals("UTC-04:00 · DST active", TimeZoneUtils.offsetAndDst(summer));
    }

    @Test
    public void londonDstTransitions() {
        ZonedDateTime winter = ZonedDateTime.of(
                LocalDateTime.of(2024, 1, 15, 12, 0), ZoneId.of("Europe/London"));
        ZonedDateTime summer = ZonedDateTime.of(
                LocalDateTime.of(2024, 7, 15, 12, 0), ZoneId.of("Europe/London"));

        assertEquals("UTC+00:00 · DST inactive", TimeZoneUtils.offsetAndDst(winter));
        assertEquals("UTC+01:00 · DST active", TimeZoneUtils.offsetAndDst(summer));
    }

    @Test
    public void springForwardGapIsResolvedForward() {
        // 02:30 does not exist on 2024-03-10 in New York; java.time moves it to 03:30 EDT.
        ZonedDateTime gap = ZonedDateTime.of(
                LocalDateTime.of(2024, 3, 10, 2, 30), ZoneId.of("America/New_York"));
        assertEquals(3, gap.getHour());
        assertEquals(30, gap.getMinute());
        assertEquals(ZoneOffset.ofHours(-4), gap.getOffset());
    }

    @Test
    public void autumnAmbiguityUsesEarlierOffset() {
        // 01:30 occurs twice on 2024-11-03 in New York; java.time picks the earlier (EDT) offset.
        ZonedDateTime ambiguous = ZonedDateTime.of(
                LocalDateTime.of(2024, 11, 3, 1, 30), ZoneId.of("America/New_York"));
        assertEquals(ZoneOffset.ofHours(-4), ambiguous.getOffset());
    }

    @Test
    public void dayDifferenceLabels() {
        LocalDate source = LocalDate.of(2024, 5, 10);
        assertEquals("Same calendar day", TimeZoneUtils.dayDifferenceLabel(source, source));
        assertEquals("Following day (+1 day)",
                TimeZoneUtils.dayDifferenceLabel(source, source.plusDays(1)));
        assertEquals("Previous day (-1 day)",
                TimeZoneUtils.dayDifferenceLabel(source, source.minusDays(1)));
        assertEquals("Following day (+3 days)",
                TimeZoneUtils.dayDifferenceLabel(source, source.plusDays(3)));
        assertEquals("Previous day (-2 days)",
                TimeZoneUtils.dayDifferenceLabel(source, source.minusDays(2)));
    }

    @Test
    public void dateAndTimeFormatting() {
        assertEquals("Mon, 15 Jan 2024", TimeZoneUtils.formatDate(LocalDate.of(2024, 1, 15)));
        assertEquals("09:05:07", TimeZoneUtils.formatTime(LocalTime.of(9, 5, 7)));
        ZonedDateTime dateTime = ZonedDateTime.of(
                LocalDateTime.of(2024, 1, 15, 9, 5, 7), ZoneId.of("UTC"));
        assertEquals("Mon, 15 Jan 2024, 09:05:07", TimeZoneUtils.formatDateTime(dateTime));
    }

    @Test
    public void everyCataloguedZoneIsResolvable() {
        List<City> cities = CityData.getCities();
        assertEquals(41, cities.size());
        for (City city : cities) {
            ZoneId zone = city.getZone();
            assertNotNull("Missing zone for " + city.name, zone);
            ZonedDateTime winter = ZonedDateTime.of(LocalDateTime.of(2024, 1, 15, 12, 0), zone);
            ZonedDateTime summer = ZonedDateTime.of(LocalDateTime.of(2024, 7, 15, 12, 0), zone);
            assertTrue(TimeZoneUtils.offsetAndDst(winter).startsWith("UTC"));
            assertTrue(TimeZoneUtils.offsetAndDst(summer).startsWith("UTC"));
        }
    }
}
