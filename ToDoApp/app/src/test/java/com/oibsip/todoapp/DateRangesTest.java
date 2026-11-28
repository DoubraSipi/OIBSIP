package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DateRangesTest {

    private static long time(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis();
    }

    @Test
    public void startOfDayTruncatesTimeFields() {
        long midday = time(2026, Calendar.NOVEMBER, 26, 13, 45);
        assertEqualsTime(time(2026, Calendar.NOVEMBER, 26, 0, 0), DateRanges.startOfDay(midday));
    }

    private static void assertEqualsTime(long expected, long actual) {
        org.junit.Assert.assertEquals(expected, actual);
    }

    @Test
    public void isTodayUsesLocalCalendarDay() {
        long now = time(2026, Calendar.NOVEMBER, 26, 15, 0);
        assertTrue(DateRanges.isToday(time(2026, Calendar.NOVEMBER, 26, 8, 0), now));
        assertFalse(DateRanges.isToday(time(2026, Calendar.NOVEMBER, 25, 23, 59), now));
        assertFalse(DateRanges.isToday(time(2026, Calendar.NOVEMBER, 27, 0, 1), now));
    }

    @Test
    public void isOverdueIgnoresCompletedAndFutureItems() {
        long now = time(2026, Calendar.NOVEMBER, 26, 15, 0);
        long past = time(2026, Calendar.NOVEMBER, 26, 10, 0);
        long future = time(2026, Calendar.NOVEMBER, 27, 10, 0);

        assertTrue(DateRanges.isOverdue(past, false, now));
        assertFalse(DateRanges.isOverdue(past, true, now));
        assertFalse(DateRanges.isOverdue(future, false, now));
        assertFalse(DateRanges.isOverdue(0, false, now));
    }
}
