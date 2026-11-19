package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

public class TimeZoneCatalogTest {

    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

    @Test
    public void resolvesIanaRegionZones() {
        TimeZoneCatalog.ZoneOption lagos = TimeZoneCatalog.resolve("Africa/Lagos");
        assertEquals("Africa/Lagos", lagos.id);
        assertFalse(lagos.fixedOffset);
        assertTrue(lagos.label.contains("Lagos"));
        assertTrue(TimeZoneCatalog.regionZones().contains(lagos));
        assertEquals(lagos, TimeZoneCatalog.resolve(" Africa/Lagos "));
    }

    @Test
    public void resolvesFixedOffsetsIncludingFractionalAndSecondValues() {
        TimeZoneCatalog.ZoneOption kathmandu = TimeZoneCatalog.resolve("UTC+05:45");
        assertEquals("+05:45", kathmandu.id);
        assertEquals("UTC+05:45", kathmandu.label);
        assertTrue(kathmandu.fixedOffset);

        assertEquals("+05:45", TimeZoneCatalog.resolve("+05:45").id);
        assertEquals("+05:45", TimeZoneCatalog.resolve("GMT+05:45").id);
        assertEquals("Z", TimeZoneCatalog.resolve("UTC").id);
        assertEquals("Z", TimeZoneCatalog.resolve("Z").id);
        assertEquals("+05:41:03", TimeZoneCatalog.resolve("UTC+05:41:03").id);
        assertEquals("-00:44:30", TimeZoneCatalog.resolve("-00:44:30").id);
        assertTrue(TimeZoneCatalog.fixedOffsets().contains(kathmandu));
    }

    @Test
    public void rejectsUnknownZonesAndOffsets() {
        assertRejectedZone("Mars/Olympus");
        assertRejectedZone("UTC+99:99");
        assertRejectedZone("   ");
    }

    @Test
    public void unavailableZonesFallBackToFixedUtc() {
        TimeZoneCatalog.ZoneOption fallback = TimeZoneCatalog.resolveOrDefault("Mars/Olympus");

        assertEquals("Z", fallback.id);
        assertTrue(fallback.fixedOffset);
        assertNotNull(ZonedDateTime.now(fallback.zone()));
    }

    private static void assertRejectedZone(String value) {
        try {
            TimeZoneCatalog.resolve(value);
            fail("Expected DateTimeException for " + value);
        } catch (DateTimeException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void searchesZonesAndOffsets() {
        List<TimeZoneCatalog.ZoneOption> auckland =
                TimeZoneCatalog.search("Pacific/Auckland", 20);
        assertFalse(auckland.isEmpty());
        assertTrue(hasId(auckland, "Pacific/Auckland"));

        List<TimeZoneCatalog.ZoneOption> offset =
                TimeZoneCatalog.search("UTC+05:45", 20);
        assertFalse(offset.isEmpty());
        assertTrue(hasId(offset, "+05:45"));

        assertTrue(TimeZoneCatalog.search("zzzz", 20).isEmpty());
        assertTrue(TimeZoneCatalog.search("Tokyo", 5).size() <= 5);
    }

    private static boolean hasId(List<TimeZoneCatalog.ZoneOption> options, String id) {
        for (TimeZoneCatalog.ZoneOption option : options) {
            if (option.id.equals(id)) return true;
        }
        return false;
    }

    @Test
    public void parsesFlexibleDateAndTimeEntry() {
        LocalDate expectedDate = LocalDate.of(2026, 11, 17);
        assertEquals(expectedDate, TimeZoneCatalog.parseDate("2026-11-17"));
        assertEquals(expectedDate, TimeZoneCatalog.parseDate("11/17/2026"));
        assertEquals(expectedDate, TimeZoneCatalog.parseDate("17 Nov 2026"));

        LocalTime expectedTime = LocalTime.of(14, 5, 7);
        assertEquals(expectedTime, TimeZoneCatalog.parseTime("14:05:07"));
        assertEquals(LocalTime.of(14, 5), TimeZoneCatalog.parseTime("2:05 PM"));
        assertEquals(LocalTime.of(9, 30), TimeZoneCatalog.parseTime("9:30"));
        assertEquals("14:05:07", TimeZoneCatalog.isoTime(expectedTime));

        try {
            TimeZoneCatalog.parseDate("17-11-2026");
            fail("Expected invalid date to be rejected");
        } catch (DateTimeParseException expected) {
            // Expected.
        }
        try {
            TimeZoneCatalog.parseTime("25:70");
            fail("Expected invalid time to be rejected");
        } catch (DateTimeParseException expected) {
            // Expected.
        }
    }

    @Test
    public void springForwardGapIsExplicit() {
        LocalDateTime gap = LocalDateTime.of(2024, 3, 10, 2, 30);
        TimeZoneCatalog.Resolution resolution = TimeZoneCatalog.analyze(gap, NEW_YORK);

        assertEquals(TimeZoneCatalog.ResolutionKind.GAP, resolution.kind);
        assertTrue(resolution.validOffsets.isEmpty());
        assertNotNull(resolution.transition);
        assertEquals(LocalDateTime.of(2024, 3, 10, 3, 30), resolution.shiftedForward);
        assertEquals(LocalDateTime.of(2024, 3, 10, 1, 30), resolution.shiftedBackward);

        ZonedDateTime forward = TimeZoneCatalog.resolve(gap, NEW_YORK, 0, true);
        assertEquals(3, forward.getHour());
        assertEquals(ZoneOffset.ofHours(-4), forward.getOffset());

        ZonedDateTime backward = TimeZoneCatalog.resolve(gap, NEW_YORK, 0, false);
        assertEquals(1, backward.getHour());
        assertEquals(ZoneOffset.ofHours(-5), backward.getOffset());
    }

    @Test
    public void autumnOverlapExposesBothOffsets() {
        LocalDateTime overlap = LocalDateTime.of(2024, 11, 3, 1, 30);
        TimeZoneCatalog.Resolution resolution = TimeZoneCatalog.analyze(overlap, NEW_YORK);

        assertEquals(TimeZoneCatalog.ResolutionKind.AMBIGUOUS, resolution.kind);
        assertEquals(2, resolution.validOffsets.size());
        assertEquals(ZoneOffset.ofHours(-4), resolution.validOffsets.get(0));
        assertEquals(ZoneOffset.ofHours(-5), resolution.validOffsets.get(1));

        assertEquals(ZoneOffset.ofHours(-4),
                TimeZoneCatalog.resolve(overlap, NEW_YORK, 0, true).getOffset());
        assertEquals(ZoneOffset.ofHours(-5),
                TimeZoneCatalog.resolve(overlap, NEW_YORK, 1, true).getOffset());
    }

    @Test
    public void ordinaryTimesNeedNoChoice() {
        TimeZoneCatalog.Resolution resolution = TimeZoneCatalog.analyze(
                LocalDateTime.of(2026, 1, 15, 12, 0), NEW_YORK);
        assertEquals(TimeZoneCatalog.ResolutionKind.NORMAL, resolution.kind);
        assertEquals(1, resolution.validOffsets.size());
    }

    @Test
    public void conversionsSupportPreviousAndNextCalendarDays() {
        ZonedDateTime lateInNewYork = ZonedDateTime.of(
                LocalDateTime.of(2026, 11, 17, 23, 30), NEW_YORK);
        ZonedDateTime inTokyo = lateInNewYork.withZoneSameInstant(ZoneId.of("Asia/Tokyo"));
        assertEquals(LocalDate.of(2026, 11, 18), inTokyo.toLocalDate());
        assertEquals("Following day (+1 day)", TimeZoneUtils.dayDifferenceLabel(
                lateInNewYork.toLocalDate(), inTokyo.toLocalDate()));

        ZonedDateTime earlyInNewYork = ZonedDateTime.of(
                LocalDateTime.of(2026, 11, 17, 6, 30), NEW_YORK);
        ZonedDateTime inAuckland = earlyInNewYork.withZoneSameInstant(
                ZoneId.of("Pacific/Auckland"));
        assertEquals(LocalDate.of(2026, 11, 18), inAuckland.toLocalDate());

        ZonedDateTime lateInTokyo = ZonedDateTime.of(
                LocalDateTime.of(2026, 11, 17, 23, 30), ZoneId.of("Asia/Tokyo"));
        ZonedDateTime backInNewYork = lateInTokyo.withZoneSameInstant(NEW_YORK);
        assertEquals(LocalDate.of(2026, 11, 17), backInNewYork.toLocalDate());
        assertEquals("Same calendar day", TimeZoneUtils.dayDifferenceLabel(
                lateInTokyo.toLocalDate(), backInNewYork.toLocalDate()));
    }
}
