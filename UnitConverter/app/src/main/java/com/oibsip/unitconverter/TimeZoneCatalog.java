package com.oibsip.unitconverter;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Pure time-zone catalog and rule analysis.
 *
 * <p>No Android APIs are used here so search, fixed-offset handling and DST
 * edge cases can be verified with JVM tests. The actual instant conversion is
 * still performed by {@code java.time} in the screen; this class only resolves
 * selections and explains the rules that {@code java.time} applies.</p>
 */
public final class TimeZoneCatalog {

    public enum ResolutionKind { NORMAL, GAP, AMBIGUOUS }

    public static final class ZoneOption {
        public final String id;
        public final String label;
        public final boolean fixedOffset;

        private ZoneOption(String id, String label, boolean fixedOffset) {
            this.id = id;
            this.label = label;
            this.fixedOffset = fixedOffset;
        }

        public ZoneId zone() {
            return ZoneId.of(id);
        }

        @Override
        public String toString() {
            return label;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof ZoneOption)) return false;
            ZoneOption option = (ZoneOption) other;
            return fixedOffset == option.fixedOffset && Objects.equals(id, option.id);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, fixedOffset);
        }
    }

    public static final class Resolution {
        public final ResolutionKind kind;
        public final List<ZoneOffset> validOffsets;
        public final ZoneOffsetTransition transition;
        public final LocalDateTime shiftedForward;
        public final LocalDateTime shiftedBackward;

        private Resolution(ResolutionKind kind, List<ZoneOffset> validOffsets,
                           ZoneOffsetTransition transition, LocalDateTime shiftedForward,
                           LocalDateTime shiftedBackward) {
            this.kind = kind;
            this.validOffsets = Collections.unmodifiableList(validOffsets);
            this.transition = transition;
            this.shiftedForward = shiftedForward;
            this.shiftedBackward = shiftedBackward;
        }
    }

    private static final DateTimeFormatter ABBREVIATION =
            DateTimeFormatter.ofPattern("z", Locale.US);
    private static final DateTimeFormatter ISO_TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter TIME_24_HOUR =
            DateTimeFormatter.ofPattern("H:mm[:ss]");
    private static final DateTimeFormatter TIME_12_HOUR = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("h:mm[:ss] a")
            .toFormatter(Locale.US);
    private static final DateTimeFormatter US_DATE =
            DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US).withResolverStyle(ResolverStyle.SMART);
    private static final DateTimeFormatter TEXT_DATE =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US).withResolverStyle(ResolverStyle.SMART);

    /* Historical second-level offsets that Java can represent but that are not
       on a quarter-hour grid. Included so fixed-offset selection is not limited
       to whole or half hours. */
    private static final int[] EXTRA_OFFSET_SECONDS = {
            -2670,  // -00:44:30, historical Africa/Monrovia
            561,    // +00:09:21, historical Europe/Paris
            1172,   // +00:19:32, historical Europe/Amsterdam
            20463   // +05:41:03, historical Asia/Kathmandu
    };

    private static final List<ZoneOption> FIXED_OFFSETS = buildFixedOffsets();
    private static final List<ZoneOption> REGION_ZONES = buildRegionZones();

    private TimeZoneCatalog() {
    }

    /** All available region-based IANA zones, sorted for stable display. */
    public static List<ZoneOption> regionZones() {
        return REGION_ZONES;
    }

    /** Fixed UTC offsets on a 15-minute grid plus notable second-level offsets. */
    public static List<ZoneOption> fixedOffsets() {
        return FIXED_OFFSETS;
    }

    /** Region zones, fixed offsets and the 41 curated cities as quick presets. */
    public static List<ZoneOption> all() {
        LinkedHashSet<ZoneOption> options = new LinkedHashSet<>();
        for (City city : CityData.getCities()) {
            try {
                options.add(resolve(city.zoneId));
            } catch (DateTimeException ignored) {
                // Curated data is expected to be valid; skip anything corrupt.
            }
        }
        options.addAll(REGION_ZONES);
        options.addAll(FIXED_OFFSETS);
        return new ArrayList<>(options);
    }

    /**
     * Searches region IDs, curated city metadata and fixed-offset labels.
     * Abbreviations are deliberately not used as identifiers.
     */
    public static List<ZoneOption> search(String query, int limit) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        List<ZoneOption> candidates = all();
        if (!q.isEmpty()) {
            ZoneOption exactOffset = null;
            try {
                exactOffset = resolveFixedOffset(query);
            } catch (DateTimeException ignored) {
                // Not an offset literal; continue with text search.
            }
            List<ZoneOption> matches = new ArrayList<>();
            if (exactOffset != null) matches.add(exactOffset);
            for (ZoneOption option : candidates) {
                if (exactOffset != null && option.id.equals(exactOffset.id)) continue;
                String haystack = (option.id + " " + option.label).toLowerCase(Locale.US);
                if (haystack.contains(q)) matches.add(option);
            }
            candidates = matches;
        }
        if (limit > 0 && candidates.size() > limit) {
            return new ArrayList<>(candidates.subList(0, limit));
        }
        return candidates;
    }

    /**
     * Resolves a zone, falling back to fixed UTC when the supplied ID is
     * invalid or unavailable on this device. Used for startup defaults so a
     * missing platform time-zone rule cannot prevent a screen from opening.
     */
    public static ZoneOption resolveOrDefault(String id) {
        try {
            return resolve(id);
        } catch (DateTimeException e) {
            return resolve("UTC");
        }
    }

    /** Resolves an IANA ID, an offset literal, or an explicit UTC/GMT offset. */
    public static ZoneOption resolve(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new DateTimeException("Empty time-zone identifier");
        }
        String clean = id.trim().replace('\u2212', '-');
        if (isOffsetLiteral(clean)) {
            return resolveFixedOffset(clean);
        }
        ZoneId zone = ZoneId.of(clean);
        if (zone.getRules().isFixedOffset()) {
            return fixedOption(zone.getRules().getOffset(Instant.EPOCH));
        }
        return regionOption(zone.getId());
    }

    /** Parses UTC, GMT, Z, +05:30, UTC+05:45 and UTC-04:00-style selections. */
    public static ZoneOption resolveFixedOffset(String value) {
        if (value == null) throw new DateTimeException("Empty fixed offset");
        String text = value.trim().replace('\u2212', '-');
        String upper = text.toUpperCase(Locale.US);
        if ("UTC".equals(upper) || "GMT".equals(upper) || "Z".equals(upper)) {
            return fixedOption(ZoneOffset.UTC);
        }
        String numeric;
        if (upper.startsWith("UTC")) {
            numeric = text.substring(3).trim();
        } else if (upper.startsWith("GMT")) {
            numeric = text.substring(3).trim();
        } else {
            numeric = text;
        }
        try {
            return fixedOption(ZoneOffset.of(numeric));
        } catch (DateTimeException e) {
            throw new DateTimeException("Invalid fixed UTC offset: " + value);
        }
    }

    /** Human-readable identity: label, abbreviation, offset and DST status. */
    public static String describe(ZoneOption option, LocalDateTime at) {
        ZoneId zone = option.zone();
        ZonedDateTime atZone = at.atZone(zone);
        String abbreviation = ABBREVIATION.format(atZone);
        String suffix = option.fixedOffset
                ? " · No DST"
                : " · " + (atZone.getZone().getRules().isDaylightSavings(atZone.toInstant())
                        ? "DST" : "Standard");
        return option.label + " · " + abbreviation + " · "
                + formatOffset(atZone.getOffset()) + suffix;
    }

    public static String formatOffset(ZoneOffset offset) {
        int total = offset.getTotalSeconds();
        int abs = Math.abs(total);
        int hours = abs / 3600;
        int minutes = (abs % 3600) / 60;
        int seconds = abs % 60;
        String sign = total < 0 ? "-" : "+";
        String base = String.format(Locale.US, "UTC%s%02d:%02d", sign, hours, minutes);
        return seconds == 0 ? base : base + String.format(Locale.US, ":%02d", seconds);
    }

    public static LocalTime parseTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new DateTimeParseException("Empty time", "", 0);
        }
        String text = value.trim();
        for (DateTimeFormatter formatter : new DateTimeFormatter[]{ISO_TIME, TIME_24_HOUR, TIME_12_HOUR}) {
            try {
                return formatter.parse(text, LocalTime::from);
            } catch (DateTimeParseException ignored) {
                // Try the next supported pattern.
            }
        }
        throw new DateTimeParseException("Unsupported time format", value, 0);
    }

    public static LocalDate parseDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new DateTimeParseException("Empty date", "", 0);
        }
        String text = value.trim();
        for (DateTimeFormatter formatter : new DateTimeFormatter[]{
                DateTimeFormatter.ISO_LOCAL_DATE, US_DATE, TEXT_DATE}) {
            try {
                return LocalDate.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next supported pattern.
            }
        }
        throw new DateTimeParseException("Unsupported date format", value, 0);
    }

    public static String isoTime(LocalTime time) {
        return ISO_TIME.format(time);
    }

    /** Explains the rules java.time will apply to a local date/time in a zone. */
    public static Resolution analyze(LocalDateTime localDateTime, ZoneId zone) {
        ZoneRules rules = zone.getRules();
        List<ZoneOffset> valid = rules.getValidOffsets(localDateTime);
        if (valid.size() == 1) {
            return new Resolution(ResolutionKind.NORMAL, valid, null, null, null);
        }
        if (valid.isEmpty()) {
            ZoneOffsetTransition transition = rules.getTransition(localDateTime);
            if (transition == null || transition.getDuration() == null) {
                return new Resolution(ResolutionKind.NORMAL, Collections.emptyList(), null, null, null);
            }
            return new Resolution(ResolutionKind.GAP, valid, transition,
                    localDateTime.plus(transition.getDuration()),
                    localDateTime.minus(transition.getDuration()));
        }
        return new Resolution(ResolutionKind.AMBIGUOUS, valid,
                rules.getTransition(localDateTime), null, null);
    }

    /**
     * Applies an informed choice for gaps/overlaps. Conversion still happens in
     * java.time; this method only selects the local date-time or offset.
     */
    public static ZonedDateTime resolve(LocalDateTime localDateTime, ZoneId zone,
                                        int overlapOffsetIndex, boolean shiftForward) {
        Resolution resolution = analyze(localDateTime, zone);
        switch (resolution.kind) {
            case GAP:
                LocalDateTime chosen = shiftForward
                        ? resolution.shiftedForward : resolution.shiftedBackward;
                return chosen.atZone(zone);
            case AMBIGUOUS:
                int index = Math.max(0, Math.min(resolution.validOffsets.size() - 1, overlapOffsetIndex));
                return ZonedDateTime.ofInstant(
                        localDateTime.atOffset(resolution.validOffsets.get(index)).toInstant(), zone);
            case NORMAL:
            default:
                return localDateTime.atZone(zone);
        }
    }

    private static List<ZoneOption> buildRegionZones() {
        List<ZoneOption> options = new ArrayList<>();
        Set<String> availableIds;
        try {
            availableIds = ZoneId.getAvailableZoneIds();
        } catch (RuntimeException e) {
            availableIds = Collections.emptySet();
        }
        if (availableIds == null) availableIds = Collections.emptySet();
        for (String id : availableIds) {
            if (id == null) continue;
            try {
                ZoneId zone = ZoneId.of(id);
                if (zone.getRules().isFixedOffset()) continue;
                options.add(regionOption(id));
            } catch (RuntimeException ignored) {
                // Skip malformed or unavailable IDs supplied by the platform.
            }
        }
        Collections.sort(options, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return Collections.unmodifiableList(options);
    }

    private static List<ZoneOption> buildFixedOffsets() {
        LinkedHashSet<Integer> seconds = new LinkedHashSet<>();
        for (int value = -18 * 3600; value <= 18 * 3600; value += 15 * 60) {
            seconds.add(value);
        }
        for (int value : EXTRA_OFFSET_SECONDS) seconds.add(value);
        List<ZoneOption> options = new ArrayList<>();
        for (int value : seconds) {
            options.add(fixedOption(ZoneOffset.ofTotalSeconds(value)));
        }
        return Collections.unmodifiableList(options);
    }

    private static ZoneOption fixedOption(ZoneOffset offset) {
        return new ZoneOption(offset.getId(), "UTC" + formatOffset(offset).substring(3), true);
    }

    private static ZoneOption regionOption(String id) {
        int slash = id.lastIndexOf('/');
        String place = slash >= 0 ? id.substring(slash + 1) : id;
        String area = slash >= 0 ? id.substring(0, slash) : "";
        place = place.replace('_', ' ');
        String label = area.isEmpty() ? place : place + " (" + area + ")";
        return new ZoneOption(id, label, false);
    }

    private static boolean isOffsetLiteral(String value) {
        String upper = value.toUpperCase(Locale.US);
        if ("UTC".equals(upper) || "GMT".equals(upper) || "Z".equals(upper)) return true;
        String numeric = upper.startsWith("UTC") || upper.startsWith("GMT")
                ? value.substring(3).trim() : value;
        return numeric.matches("[+-]\\d{1,2}(:\\d{2}){0,2}");
    }
}
