package com.oibsip.unitconverter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure description of the app's two-section navigation structure.
 *
 * <p>Kept free of Android resources so the section organisation and destination
 * mapping can be covered by JVM tests.</p>
 */
public final class NavigationStructure {

    public static final String CONVERT = "CONVERT";
    public static final String TIME = "TIME";

    public static final String DESTINATION_CONVERT = "MultiConvertActivity";
    public static final String DESTINATION_TIME = "TimeActivity";

    private static final List<String> PRIMARY_SECTIONS =
            Collections.unmodifiableList(Arrays.asList(CONVERT, TIME));
    private static final List<String> CONVERT_SUB_SECTIONS =
            Collections.unmodifiableList(Arrays.asList("Unit", "Currency"));
    private static final List<String> TIME_SUB_SECTIONS =
            Collections.unmodifiableList(Arrays.asList("Duration", "Time Zone"));

    private NavigationStructure() {
    }

    public static List<String> primarySections() {
        return PRIMARY_SECTIONS;
    }

    public static List<String> subSections(String section) {
        if (CONVERT.equals(section)) return CONVERT_SUB_SECTIONS;
        if (TIME.equals(section)) return TIME_SUB_SECTIONS;
        return Collections.emptyList();
    }

    public static String destinationFor(String section) {
        if (CONVERT.equals(section)) return DESTINATION_CONVERT;
        if (TIME.equals(section)) return DESTINATION_TIME;
        return null;
    }

    public static boolean isPrimarySection(String section) {
        return PRIMARY_SECTIONS.contains(section);
    }
}
