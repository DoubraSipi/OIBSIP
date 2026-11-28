package com.oibsip.todoapp;

import java.util.Calendar;

/** Pure date helpers shared by the dashboard and unit tests. */
final class DateRanges {

    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private DateRanges() {
    }

    static long startOfDay(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    static boolean isToday(long timestamp, long now) {
        long start = startOfDay(now);
        return timestamp >= start && timestamp < start + DAY_MS;
    }

    static boolean isOverdue(long dueDate, boolean completed, long now) {
        return !completed && dueDate > 0 && dueDate < now;
    }
}
