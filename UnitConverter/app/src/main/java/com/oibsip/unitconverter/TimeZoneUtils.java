package com.oibsip.unitconverter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public class TimeZoneUtils {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault());
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault());
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy, HH:mm:ss", Locale.getDefault());

    public static String formatDate(LocalDate date) {
        return DATE_FORMAT.format(date);
    }

    public static String formatTime(LocalTime time) {
        return TIME_FORMAT.format(time);
    }

    public static String formatDateTime(ZonedDateTime dateTime) {
        return DATE_TIME_FORMAT.format(dateTime);
    }

    public static String formatOffset(ZoneOffset offset) {
        int totalSeconds = offset.getTotalSeconds();
        int abs = Math.abs(totalSeconds);
        int hours = abs / 3600;
        int minutes = (abs % 3600) / 60;
        int seconds = abs % 60;
        String sign = totalSeconds < 0 ? "-" : "+";
        String base = String.format(Locale.US, "UTC%s%02d:%02d", sign, hours, minutes);
        return seconds == 0 ? base : base + String.format(Locale.US, ":%02d", seconds);
    }

    public static String offsetAndDst(ZonedDateTime dateTime) {
        String offset = formatOffset(dateTime.getOffset());
        if (dateTime.getZone().getRules().isFixedOffset()) {
            return offset + " · No DST";
        }
        boolean dst = dateTime.getZone().getRules().isDaylightSavings(dateTime.toInstant());
        return offset + (dst ? " · DST active" : " · DST inactive");
    }

    public static String dayDifferenceLabel(LocalDate sourceDate, LocalDate destinationDate) {
        long days = ChronoUnit.DAYS.between(sourceDate, destinationDate);
        if (days == 0) {
            return "Same calendar day";
        }
        if (days == 1) {
            return "Following day (+1 day)";
        }
        if (days == -1) {
            return "Previous day (-1 day)";
        }
        if (days > 1) {
            return "Following day (+" + days + " days)";
        }
        return "Previous day (" + days + " days)";
    }
}
