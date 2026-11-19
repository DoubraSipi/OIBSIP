package com.oibsip.unitconverter;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Shared, versioned description of a conversion request.
 *
 * <p>Used for navigation extras, QuickSpace items and Scan-to-Convert handoff.
 * It deliberately contains no conversion logic; converters stay in the
 * existing engines.</p>
 */
public final class ConversionConfig {

    public static final String EXTRA_CONFIG_JSON = "com.oibsip.unitconverter.extra.CONFIG_JSON";

    public static final String TYPE_UNIT = "UNIT";
    public static final String TYPE_CURRENCY = "CURRENCY";
    public static final String TYPE_TIME = "TIME";
    public static final String TYPE_TIMEZONE = "TIMEZONE";
    public static final String TYPE_CALC = "CALC";

    public static final String FORMAT_AUTOMATIC = "automatic";
    public static final String FORMAT_FIXED = "fixed";

    private static final int VERSION = 1;
    private static final int MAX_TARGETS = 8;
    private static final int MAX_FIELD_LENGTH = 128;

    private static final Set<String> TYPES = new HashSet<>(Arrays.asList(
            TYPE_UNIT, TYPE_CURRENCY, TYPE_TIME, TYPE_TIMEZONE, TYPE_CALC));
    private static final Set<String> FORMATS = new HashSet<>(Arrays.asList(
            FORMAT_AUTOMATIC, FORMAT_FIXED));

    private final String type;
    private final String value;
    private final String source;
    private final List<String> targets;
    private final String date;
    private final String time;
    private final String sourceZone;
    private final String destinationZone;
    private final int precision;
    private final String numberFormat;
    private final String note;

    private ConversionConfig(Builder b) {
        this.type = b.type;
        this.value = b.value;
        this.source = b.source;
        this.targets = Collections.unmodifiableList(new ArrayList<>(b.targets));
        this.date = b.date;
        this.time = b.time;
        this.sourceZone = b.sourceZone;
        this.destinationZone = b.destinationZone;
        this.precision = b.precision;
        this.numberFormat = b.numberFormat;
        this.note = b.note;
    }

    public static Builder builder(String type) {
        return new Builder(type);
    }

    public String getType() {
        return type;
    }

    public String getValue() {
        return value;
    }

    public String getSource() {
        return source;
    }

    public List<String> getTargets() {
        return targets;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }

    public String getSourceZone() {
        return sourceZone;
    }

    public String getDestinationZone() {
        return destinationZone;
    }

    public int getPrecision() {
        return precision;
    }

    public String getNumberFormat() {
        return numberFormat;
    }

    public String getNote() {
        return note;
    }

    public String toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("version", VERSION);
            object.put("type", type);
            putOptional(object, "value", value);
            putOptional(object, "source", source);
            JSONArray array = new JSONArray();
            for (String target : targets) {
                array.put(target);
            }
            object.put("targets", array);
            putOptional(object, "date", date);
            putOptional(object, "time", time);
            putOptional(object, "sourceZone", sourceZone);
            putOptional(object, "destinationZone", destinationZone);
            putOptional(object, "numberFormat", numberFormat);
            putOptional(object, "note", note);
            if (precision >= 0) {
                object.put("precision", precision);
            }
        } catch (JSONException e) {
            // All values are primitives and strings, so this cannot happen in practice.
            throw new IllegalStateException("Could not serialize conversion config", e);
        }
        return object.toString();
    }

    public static ConversionConfig fromJson(String json) throws ValidationException {
        if (json == null || json.trim().isEmpty()) {
            throw new ValidationException("Empty configuration");
        }
        JSONObject object;
        try {
            object = new JSONObject(json);
        } catch (JSONException e) {
            throw new ValidationException("Malformed configuration JSON");
        }

        int version = object.optInt("version", -1);
        if (version != VERSION) {
            throw new ValidationException("Unsupported configuration version");
        }

        String type = readText(object, "type", true);
        if (type == null || !TYPES.contains(type)) {
            throw new ValidationException("Unknown conversion type");
        }

        Builder builder = new Builder(type);
        builder.value(readText(object, "value", false));
        builder.source(readText(object, "source", false));
        builder.date(readText(object, "date", false));
        builder.time(readText(object, "time", false));
        builder.sourceZone(readText(object, "sourceZone", false));
        builder.destinationZone(readText(object, "destinationZone", false));
        builder.numberFormat(readText(object, "numberFormat", false));
        builder.note(readText(object, "note", false));

        if (object.has("targets") && !object.isNull("targets")) {
            Object raw = object.opt("targets");
            if (!(raw instanceof JSONArray)) {
                throw new ValidationException("Targets must be an array");
            }
            JSONArray array = (JSONArray) raw;
            if (array.length() > MAX_TARGETS) {
                throw new ValidationException("Too many targets (maximum " + MAX_TARGETS + ")");
            }
            for (int i = 0; i < array.length(); i++) {
                Object item = array.opt(i);
                if (!(item instanceof String)) {
                    throw new ValidationException("Invalid target entry");
                }
                String target = sanitize((String) item, "target");
                if (target == null) {
                    throw new ValidationException("Invalid target entry");
                }
                builder.addTarget(target);
            }
        }

        if (object.has("precision") && !object.isNull("precision")) {
            Object raw = object.opt("precision");
            if (!(raw instanceof Number)) {
                throw new ValidationException("Invalid precision");
            }
            builder.precision(((Number) raw).intValue());
        }

        try {
            return builder.build();
        } catch (ValidationException e) {
            throw e;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ConversionConfig)) return false;
        ConversionConfig c = (ConversionConfig) other;
        return precision == c.precision
                && Objects.equals(type, c.type)
                && Objects.equals(value, c.value)
                && Objects.equals(source, c.source)
                && Objects.equals(targets, c.targets)
                && Objects.equals(date, c.date)
                && Objects.equals(time, c.time)
                && Objects.equals(sourceZone, c.sourceZone)
                && Objects.equals(destinationZone, c.destinationZone)
                && Objects.equals(numberFormat, c.numberFormat)
                && Objects.equals(note, c.note);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, value, source, targets, date, time, sourceZone,
                destinationZone, precision, numberFormat, note);
    }

    private static void putOptional(JSONObject object, String key, String value) throws JSONException {
        if (value != null) {
            object.put(key, value);
        }
    }

    private static String readText(JSONObject object, String key, boolean required)
            throws ValidationException {
        if (!object.has(key) || object.isNull(key)) {
            if (required) {
                throw new ValidationException("Missing " + key);
            }
            return null;
        }
        Object raw = object.opt(key);
        if (!(raw instanceof String)) {
            throw new ValidationException("Invalid " + key);
        }
        return sanitize((String) raw, key);
    }

    private static String sanitize(String raw, String field) throws ValidationException {
        String trimmed = raw == null ? null : raw.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_FIELD_LENGTH) {
            throw new ValidationException("Field too long: " + field);
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (trimmed.charAt(i) < 32 || trimmed.charAt(i) == 127) {
                throw new ValidationException("Invalid characters in " + field);
            }
        }
        return trimmed;
    }

    public static final class Builder {
        private final String type;
        private String value;
        private String source;
        private final List<String> targets = new ArrayList<>();
        private String date;
        private String time;
        private String sourceZone;
        private String destinationZone;
        private int precision = -1;
        private String numberFormat;
        private String note;

        private Builder(String type) {
            this.type = type;
        }

        public Builder value(String value) {
            this.value = value;
            return this;
        }

        public Builder source(String source) {
            this.source = source;
            return this;
        }

        public Builder targets(List<String> targets) {
            this.targets.clear();
            if (targets != null) {
                this.targets.addAll(targets);
            }
            return this;
        }

        public Builder addTarget(String target) {
            this.targets.add(target);
            return this;
        }

        public Builder date(String date) {
            this.date = date;
            return this;
        }

        public Builder time(String time) {
            this.time = time;
            return this;
        }

        public Builder sourceZone(String sourceZone) {
            this.sourceZone = sourceZone;
            return this;
        }

        public Builder destinationZone(String destinationZone) {
            this.destinationZone = destinationZone;
            return this;
        }

        public Builder precision(int precision) {
            this.precision = precision;
            return this;
        }

        public Builder numberFormat(String numberFormat) {
            this.numberFormat = numberFormat;
            return this;
        }

        public Builder note(String note) {
            this.note = note;
            return this;
        }

        public ConversionConfig build() throws ValidationException {
            if (type == null || !TYPES.contains(type)) {
                throw new ValidationException("Unknown conversion type");
            }
            value = checked(value, "value");
            source = checked(source, "source");
            date = checked(date, "date");
            time = checked(time, "time");
            sourceZone = checked(sourceZone, "sourceZone");
            destinationZone = checked(destinationZone, "destinationZone");
            numberFormat = checked(numberFormat, "numberFormat");
            note = checked(note, "note");

            if (targets.size() > MAX_TARGETS) {
                throw new ValidationException("Too many targets (maximum " + MAX_TARGETS + ")");
            }
            List<String> cleanTargets = new ArrayList<>();
            for (String target : targets) {
                String clean = checked(target, "target");
                if (clean == null) {
                    throw new ValidationException("Invalid target entry");
                }
                cleanTargets.add(clean);
            }
            targets.clear();
            targets.addAll(cleanTargets);

            if (value != null && (TYPE_UNIT.equals(type) || TYPE_CURRENCY.equals(type)
                    || TYPE_TIME.equals(type))) {
                try {
                    double parsed = Double.parseDouble(value);
                    if (!Double.isFinite(parsed)) {
                        throw new ValidationException("Value must be a finite number");
                    }
                } catch (NumberFormatException e) {
                    throw new ValidationException("Value must be a number");
                }
            }
            if (date != null) {
                try {
                    LocalDate.parse(date);
                } catch (DateTimeParseException e) {
                    throw new ValidationException("Invalid date (expected YYYY-MM-DD)");
                }
            }
            if (time != null) {
                try {
                    LocalTime.parse(time);
                } catch (DateTimeParseException e) {
                    throw new ValidationException("Invalid time (expected HH:mm)");
                }
            }
            if (sourceZone != null) {
                validateZone(sourceZone, "sourceZone");
            }
            if (destinationZone != null) {
                validateZone(destinationZone, "destinationZone");
            }
            if (precision < -1 || precision > 10) {
                throw new ValidationException("Invalid precision");
            }
            if (numberFormat != null && !FORMATS.contains(numberFormat)) {
                throw new ValidationException("Invalid number format");
            }
            return new ConversionConfig(this);
        }

        private static String checked(String raw, String field) throws ValidationException {
            if (raw == null) return null;
            return sanitize(raw, field);
        }

        private static void validateZone(String zone, String field) throws ValidationException {
            try {
                ZoneId.of(zone);
            } catch (RuntimeException e) {
                throw new ValidationException("Invalid time zone in " + field);
            }
        }
    }

    public static final class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }
}
