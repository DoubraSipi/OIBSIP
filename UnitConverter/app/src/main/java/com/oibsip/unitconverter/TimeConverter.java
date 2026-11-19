package com.oibsip.unitconverter;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TimeConverter {

    public static final double AVERAGE_MONTH_DAYS = 30.436875;
    public static final double AVERAGE_YEAR_DAYS = 365.2425;

    private static final Map<String, Double> UNIT_TO_SECONDS = new LinkedHashMap<>();

    static {
        UNIT_TO_SECONDS.put("Milliseconds", 0.001);
        UNIT_TO_SECONDS.put("Seconds", 1.0);
        UNIT_TO_SECONDS.put("Minutes", 60.0);
        UNIT_TO_SECONDS.put("Hours", 3600.0);
        UNIT_TO_SECONDS.put("Days", 86400.0);
        UNIT_TO_SECONDS.put("Weeks", 604800.0);
        UNIT_TO_SECONDS.put("Months", AVERAGE_MONTH_DAYS * 86400.0);
        UNIT_TO_SECONDS.put("Years", AVERAGE_YEAR_DAYS * 86400.0);
    }

    public static List<String> getUnits() {
        return Arrays.asList("Milliseconds", "Seconds", "Minutes", "Hours", "Days", "Weeks", "Months", "Years");
    }

    public static double convert(String fromUnit, String toUnit, double value) {
        Double from = UNIT_TO_SECONDS.get(fromUnit);
        Double to = UNIT_TO_SECONDS.get(toUnit);
        if (from == null || to == null) {
            throw new IllegalArgumentException("Unsupported duration unit");
        }
        return value * from / to;
    }

    public static String formatBreakdown(long totalSeconds) {
        boolean negative = totalSeconds < 0;
        long abs = Math.abs(totalSeconds);
        long days = abs / 86400;
        long hours = (abs % 86400) / 3600;
        long minutes = (abs % 3600) / 60;
        long seconds = abs % 60;

        StringBuilder sb = new StringBuilder();
        if (negative) sb.append("-");
        if (days > 0) {
            sb.append(days).append(days == 1 ? " day, " : " days, ");
        }
        sb.append(String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds));
        return sb.toString();
    }

    public static double secondsFromParts(long hours, long minutes, long seconds) {
        return hours * 3600.0 + minutes * 60.0 + seconds;
    }
}
