package com.oibsip.unitconverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure aggregation helpers for Multi-Convert.
 *
 * <p>No Android UI or persistence lives here: existing conversion engines are
 * reused verbatim, and currency rates arrive through a small {@link QuoteLookup}
 * adapter so the whole module can be unit-tested on the JVM.</p>
 */
public final class MultiConvertRepository {

    /** Cached rates older than this are flagged as stale. Mirrors CurrencyActivity. */
    public static final long STALE_THRESHOLD_MS = 12L * 60 * 60 * 1000;

    public static final String SOURCE_LIVE = "LIVE";
    public static final String SOURCE_CACHED = "CACHED";
    public static final String SOURCE_MANUAL = "MANUAL";

    private MultiConvertRepository() {
    }

    public enum Status {
        OK,
        STALE,
        UNAVAILABLE
    }

    /** Minimal, immutable quote decoupled from CurrencyRepository. */
    public static final class Quote {
        public final double rate;
        public final String source;
        public final long timestampMillis;

        public Quote(double rate, String source, long timestampMillis) {
            this.rate = rate;
            this.source = source;
            this.timestampMillis = timestampMillis;
        }
    }

    public interface QuoteLookup {
        Quote lookup(String from, String to);
    }

    public static final class Result {
        public final String target;
        public final String display;
        public final Status status;
        public final String source;
        public final long timestampMillis;
        public final String copyText;
        public final boolean available;

        Result(String target, String display, Status status, String source,
                long timestampMillis, String copyText) {
            this.target = target;
            this.display = display;
            this.status = status;
            this.source = source;
            this.timestampMillis = timestampMillis;
            this.copyText = copyText;
            this.available = status != Status.UNAVAILABLE;
        }
    }

    /** Converts one input into every target using the existing unit engine. */
    public static List<Result> convertUnits(String category, String fromUnit, double value,
            List<String> targets, int precision, String formatMode) {
        List<Result> out = new ArrayList<>();
        if (targets == null) return Collections.unmodifiableList(out);

        for (String target : targets) {
            if (target == null || target.trim().isEmpty()) continue;
            String name = target.trim();
            try {
                double converted = Converter.convert(category, fromUnit, name, value);
                String formatted = Converter.formatResult(converted, precision, formatMode);
                out.add(new Result(name, formatted, Status.OK, null, 0L,
                        describeInput(value, fromUnit) + " = " + formatted + " " + name));
            } catch (Converter.ConversionException e) {
                out.add(new Result(name, "—", Status.UNAVAILABLE, null, 0L,
                        name + ": conversion unavailable"));
            }
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Converts one input into every target using a caller-supplied rate source.
     * Each target is resolved independently, so a missing or stale rate never
     * hides the other results.
     */
    public static List<Result> convertCurrency(QuoteLookup lookup, String fromCode, double value,
            List<String> targets, int precision, String formatMode, long nowMillis) {
        List<Result> out = new ArrayList<>();
        if (targets == null) return Collections.unmodifiableList(out);

        for (String target : targets) {
            if (target == null || target.trim().isEmpty()) continue;
            String code = target.trim();
            Quote quote = lookup == null ? null : lookup.lookup(fromCode, code);
            if (quote == null || !Double.isFinite(quote.rate) || quote.rate <= 0) {
                out.add(new Result(code, "—", Status.UNAVAILABLE, null, 0L,
                        code + ": rate unavailable"));
                continue;
            }
            double converted = value * quote.rate;
            if (!Double.isFinite(converted)) {
                out.add(new Result(code, "—", Status.UNAVAILABLE, quote.source,
                        quote.timestampMillis, code + ": rate unavailable"));
                continue;
            }
            String formatted = Converter.formatResult(converted, precision, formatMode);
            Status status = statusFor(quote, nowMillis);
            out.add(new Result(code, formatted, status, quote.source, quote.timestampMillis,
                    describeInput(value, fromCode) + " = " + formatted + " " + code));
        }
        return Collections.unmodifiableList(out);
    }

    /** Manual and live rates are fresh by definition; cached rates expire after 12h. */
    public static Status statusFor(Quote quote, long nowMillis) {
        if (quote == null) return Status.UNAVAILABLE;
        if (SOURCE_MANUAL.equals(quote.source) || SOURCE_LIVE.equals(quote.source)) {
            return Status.OK;
        }
        if (quote.timestampMillis <= 0) return Status.STALE;
        return (nowMillis - quote.timestampMillis) > STALE_THRESHOLD_MS
                ? Status.STALE : Status.OK;
    }

    private static String describeInput(double value, String unit) {
        return Converter.formatResult(value, 6, SettingsManager.FORMAT_AUTOMATIC) + " " + unit;
    }
}
