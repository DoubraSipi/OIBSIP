package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class TimeConverterTest {

    private static final double EPS = 1e-9;

    @Test
    public void durationConversions() {
        assertEquals(60.0, TimeConverter.convert("Hours", "Minutes", 1), EPS);
        assertEquals(24.0, TimeConverter.convert("Days", "Hours", 1), EPS);
        assertEquals(7.0, TimeConverter.convert("Weeks", "Days", 1), EPS);
        assertEquals(5400.0, TimeConverter.convert("Minutes", "Seconds", 90), EPS);
        assertEquals(0.5, TimeConverter.convert("Milliseconds", "Seconds", 500), EPS);
        assertEquals(1.5, TimeConverter.convert("Minutes", "Hours", 90), EPS);
    }

    @Test
    public void averageMonthAndYearConstantsAreUsed() {
        assertEquals(TimeConverter.AVERAGE_MONTH_DAYS,
                TimeConverter.convert("Months", "Days", 1), EPS);
        assertEquals(TimeConverter.AVERAGE_YEAR_DAYS,
                TimeConverter.convert("Years", "Days", 1), EPS);
        assertEquals(1.0, TimeConverter.convert("Months", "Years", 12), EPS);
        assertEquals(30.436875, TimeConverter.convert("Months", "Days", 1), EPS);
        assertEquals(365.2425, TimeConverter.convert("Years", "Days", 1), EPS);
    }

    @Test
    public void breakdownFormatting() {
        assertEquals("1 day, 02:03:04", TimeConverter.formatBreakdown(93784));
        assertEquals("02:01:05", TimeConverter.formatBreakdown(7265));
        assertEquals("00:00:00", TimeConverter.formatBreakdown(0));
        assertEquals("-02:00:00", TimeConverter.formatBreakdown(-7200));
        assertEquals("2 days, 00:00:01", TimeConverter.formatBreakdown(172801));
    }

    @Test
    public void secondsFromParts() {
        assertEquals(3723.0, TimeConverter.secondsFromParts(1, 2, 3), EPS);
        assertEquals(0.0, TimeConverter.secondsFromParts(0, 0, 0), EPS);
    }

    @Test
    public void unsupportedUnitsAreRejected() {
        try {
            TimeConverter.convert("Fortnights", "Days", 1);
            fail("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("Unsupported"));
        }
    }
}
