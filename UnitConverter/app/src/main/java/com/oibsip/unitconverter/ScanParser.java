package com.oibsip.unitconverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure, on-device interpreter for text produced by OCR.
 *
 * <p>ML Kit remains the only OCR engine. This class normalizes common OCR
 * mistakes, recognizes numeric expressions using the central
 * {@link ScanUnitDictionary}, and produces reviewable candidates. It has no
 * Android dependencies, so the interpretation rules are fully unit-testable.</p>
 */
public final class ScanParser {

    private static final int LOW_CONFIDENCE = 75;

    /** A conversion candidate suggested by scanned text. */
    public static final class Candidate {
        public final String type;
        public final String value;
        public final String source;
        public final String note;
        public final String label;
        public final String preview;
        public final String originalText;
        public final String category;
        public final String issue;
        public final int score;
        public final int confidence;
        public final boolean needsConfirmation;
        public final boolean lowConfidence;
        public final List<String> options;

        Candidate(String type, String value, String source, String note,
                String label, String preview, int score) {
            this(type, value, source, note, label, preview, "", null, "", -1,
                    Collections.<String>emptyList(), false, false, score);
        }

        Candidate(String type, String value, String source, String note,
                String label, String preview, String originalText, String category,
                String issue, int confidence, List<String> options,
                boolean needsConfirmation, boolean lowConfidence, int score) {
            this.type = type;
            this.value = value;
            this.source = source;
            this.note = note;
            this.label = label;
            this.preview = preview;
            this.originalText = originalText == null ? "" : originalText;
            this.category = category == null ? "" : category;
            this.issue = issue == null ? "" : issue;
            this.confidence = confidence;
            this.options = options == null
                    ? Collections.<String>emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(options));
            this.needsConfirmation = needsConfirmation;
            this.lowConfidence = lowConfidence;
            this.score = score;
        }

        /** True when the review screen may pass this candidate to a converter. */
        public boolean canHandOff() {
            return !needsConfirmation
                    && ScanUnitDictionary.isSupported(type, categoryForCheck(), source)
                    && ScanParser.normalizeNumber(value) != null;
        }

        /**
         * True for a supported interpretation that is only blocked by low OCR
         * confidence. Such a value must be explicitly confirmed by the user.
         */
        public boolean canConfirmWithWarning() {
            return lowConfidence
                    && ScanUnitDictionary.isSupported(type, categoryForCheck(), source)
                    && ScanParser.normalizeNumber(value) != null;
        }

        private String categoryForCheck() {
            if (ConversionConfig.TYPE_UNIT.equals(type)) {
                return note == null || note.trim().isEmpty() ? category : note;
            }
            return category;
        }

        /** Default targets for this candidate, excluding its own source. */
        public List<String> toConfigTargets() {
            if (!ScanUnitDictionary.isSupported(type, categoryForCheck(), source)
                    || ScanParser.normalizeNumber(value) == null) {
                return Collections.emptyList();
            }
            return defaultTargets(type, categoryForCheck(), source);
        }

        /** Builds a validated shared config ready for navigation / QuickSpace. */
        public ConversionConfig toConfig(int precision, String numberFormat)
                throws ConversionConfig.ValidationException {
            if (!canHandOff()) {
                throw new ConversionConfig.ValidationException(
                        issue.isEmpty() ? "Recognized value needs confirmation" : issue);
            }
            ConversionConfig.Builder builder = ConversionConfig.builder(type)
                    .value(value)
                    .source(source)
                    .precision(precision)
                    .numberFormat(numberFormat);
            if (note != null) builder.note(note);
            for (String target : defaultTargets(type, categoryForCheck(), source)) {
                builder.addTarget(target);
            }
            return builder.build();
        }
    }

    private static final Pattern NUMBER = Pattern.compile(
            "(?<![\\p{L}\\p{N}])([-+]?(?:\\d[\\d., \\t]{0,18}\\d|\\d)(?:[eE][-+]?\\d+)?)");
    private static final Pattern TIME_CLOCK = Pattern.compile(
            "(?<!\\d)(\\d{1,3}):([0-5]\\d)(?::([0-5]\\d))?(?!\\d)");
    private static final int MAX_CANDIDATES = 12;

    private ScanParser() {
    }

    /** Normalizes harmless OCR output differences for display in the review field. */
    public static String cleanForReview(String raw) {
        if (raw == null) return "";
        String text = raw
                .replace('\u00a0', ' ')
                .replace('\u200b', ' ')
                .replace('\u2010', '-')
                .replace('\u2011', '-')
                .replace('\u2012', '-')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2212', '-');
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') continue;
            if (c >= 32 || c == '\n' || c == '\t') out.append(c);
        }
        return out.toString().trim();
    }

    /**
     * Applies conservative OCR spelling corrections before interpretation.
     * The original recognized text is still retained separately for review.
     */
    public static String normalizeOcrText(String raw) {
        String text = cleanForReview(raw);
        if (text.isEmpty()) return text;
        text = text.replaceAll("(?i)\\bkrn\\b", "km");
        text = text.replaceAll("(?<=\\d)[Oo](?=\\d)", "0");
        text = text.replaceAll("(?<=\\d)[Oo]\\b", "0");
        text = text.replaceAll("(?<![\\p{L}\\p{N}])[Oo](?=\\d)", "0");
        text = text.replaceAll("(?i)\\b([kcm])\\s+(m|g|l)\\b", "$1$2");
        text = text.replaceAll("(\\u00b0|\\u00ba)\\s+([CFK])\\b", "\u00b0$2");
        text = text.replaceAll("(?i)\\b([kcm])\\s*([\\u00b2\\u00b3])\\b", "$1$2");
        return text;
    }

    /** Extracts and ranks conversion candidates from OCR text. */
    public static List<Candidate> parse(String rawText) {
        return parse(rawText, null);
    }

    /**
     * Extracts candidates with optional ML Kit line confidence values (0..1),
     * keyed by normalized line text.
     */
    public static List<Candidate> parse(String rawText, Map<String, Float> confidenceByLine) {
        String original = cleanForReview(rawText);
        String text = normalizeOcrText(original);
        if (text.isEmpty()) return Collections.emptyList();
        boolean corrected = !text.equals(original);

        Map<String, Candidate> unique = new LinkedHashMap<>();

        // Clock-like text (e.g. 02:30:00) is a duration, not a decimal number.
        Matcher clock = TIME_CLOCK.matcher(text);
        while (clock.find()) {
            long h = Long.parseLong(clock.group(1));
            long m = Long.parseLong(clock.group(2));
            long s = clock.group(3) == null ? 0 : Long.parseLong(clock.group(3));
            double hoursDecimal = h + m / 60.0 + s / 3600.0;
            String value = String.format(Locale.US, "%.4f", hoursDecimal)
                    .replaceAll("0+$", "").replaceAll("\\.$", "");
            String preview = String.format(Locale.US, "%d:%02d:%02d", h, m, s);
            int clockConfidence = confidenceFor(text, clock.start(), confidenceByLine, corrected);
            boolean lowClockConfidence = clockConfidence >= 0
                    && clockConfidence < LOW_CONFIDENCE;
            String clockIssue = lowClockConfidence
                    ? "Low recognition confidence. Confirm the value and unit." : "";
            Candidate candidate = new Candidate(
                    ConversionConfig.TYPE_TIME, value, "Hours", null,
                    "Duration", preview + " → " + value + " hours",
                    original, "Duration", clockIssue, clockConfidence,
                    lowClockConfidence
                            ? ScanUnitDictionary.supportedOptions(ConversionConfig.TYPE_TIME,
                                    "Duration")
                            : null,
                    lowClockConfidence, lowClockConfidence,
                    70 - Math.min(20, clock.start() / 20));
            unique.putIfAbsent(candidate.value + "|" + candidate.type, candidate);
        }

        // Remove clock spans so the generic number matcher does not split them.
        String withoutClocks = TIME_CLOCK.matcher(text).replaceAll(" ");

        Matcher matcher = NUMBER.matcher(withoutClocks);
        while (matcher.find() && unique.size() < MAX_CANDIDATES * 2) {
            String raw = matcher.group();
            String number = normalizeNumber(raw);
            if (number == null) continue;
            double numeric;
            try {
                numeric = Double.parseDouble(number);
            } catch (NumberFormatException e) {
                continue;
            }
            if (!Double.isFinite(numeric)) continue;

            int after = matcher.end();
            String suffix = after < withoutClocks.length()
                    ? withoutClocks.substring(after) : "";
            String unitToken = unitTokenFromSuffix(suffix, withoutClocks);
            int ocrConfidence = confidenceFor(withoutClocks, matcher.start(),
                    confidenceByLine, corrected);
            ScanUnitDictionary.Match prefixCurrency =
                    prefixCurrencyMatch(withoutClocks, matcher.start());
            Candidate candidate = prefixCurrency != null
                    ? fromMatch(prefixCurrency, number, original, withoutClocks,
                            prefixCurrency.normalizedToken, ocrConfidence)
                    : createForNumber(number, numeric, unitToken,
                            withoutClocks, original, ocrConfidence);
            if (candidate != null) {
                String line = lineContaining(text, raw);
                candidate = new Candidate(candidate.type, candidate.value, candidate.source,
                        candidate.note, candidate.label,
                        line.isEmpty() ? candidate.preview : line,
                        original, candidate.category, candidate.issue, candidate.confidence,
                        candidate.options, candidate.needsConfirmation,
                        candidate.lowConfidence,
                        candidate.score + Math.max(0, 12 - line.length() / 8));
                unique.putIfAbsent(candidate.value + "|" + candidate.type
                        + "|" + candidate.source, candidate);
            }
        }

        List<Candidate> result = new ArrayList<>(unique.values());
        Collections.sort(result, new Comparator<Candidate>() {
            @Override
            public int compare(Candidate a, Candidate b) {
                int byScore = Integer.compare(b.score, a.score);
                return byScore != 0 ? byScore : a.value.compareTo(b.value);
            }
        });
        if (result.size() > MAX_CANDIDATES) {
            return Collections.unmodifiableList(new ArrayList<>(result.subList(0, MAX_CANDIDATES)));
        }
        return Collections.unmodifiableList(result);
    }

    /** Builds a candidate from the editable value and unit fields. */
    public static Candidate fromFields(String value, String unit, String context) {
        String number = normalizeNumber(value);
        if (number == null) return null;
        double numeric = Double.parseDouble(number);
        return createForNumber(number, numeric, unit == null ? "" : unit.trim(),
                context == null ? "" : context, "", -1);
    }

    /** Accepts a currency symbol plus number, e.g. entries typed during review. */
    public static Candidate fromSymbolAndNumber(String symbol, String number) {
        String normalized = normalizeNumber(number);
        if (symbol == null || normalized == null) return null;
        ScanUnitDictionary.Match match =
                ScanUnitDictionary.resolveCurrency(symbol, "");
        if (match == null) return null;
        return fromMatch(match, normalized, "", "", symbol, match.confidence);
    }

    /** Converts a possibly thousands-separated OCR token into plain decimal text. */
    public static String normalizeNumber(String raw) {
        if (raw == null) return null;
        String value = raw.trim()
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replace(" ", "")
                .replace("\u00a0", "");
        if (value.isEmpty()) return null;

        boolean negative = value.startsWith("-");
        if (value.startsWith("-") || value.startsWith("+")) {
            value = value.substring(1);
        }
        if (value.isEmpty()) return null;

        int commas = count(value, ',');
        int dots = count(value, '.');
        if (commas > 0 && dots > 0) {
            // Mixed separators: the rightmost one is the decimal separator.
            if (value.lastIndexOf(',') > value.lastIndexOf('.')) {
                value = value.replace(".", "").replace(',', '.');
            } else {
                value = value.replace(",", "");
            }
        } else if (commas > 0) {
            String[] groups = value.split(",");
            boolean thousands = groups.length > 2
                    || (groups.length == 2 && groups[1].length() == 3);
            value = thousands ? value.replace(",", "") : value.replace(',', '.');
        }
        while (value.contains("..")) {
            value = value.replace("..", ".");
        }
        if (value.equals(".") || value.isEmpty()) return null;
        try {
            double d = Double.parseDouble(value);
            if (!Double.isFinite(d)) return null;
        } catch (NumberFormatException e) {
            return null;
        }
        return (negative ? "-" : "") + value;
    }

    private static ScanUnitDictionary.Match prefixCurrencyMatch(String text, int numberStart) {
        int available = Math.min(4, numberStart);
        for (int length = available; length >= 1; length--) {
            String candidate = text.substring(numberStart - length, numberStart).trim();
            if (candidate.isEmpty()) continue;
            ScanUnitDictionary.Match match = ScanUnitDictionary.resolveCurrency(candidate, text);
            if (match != null) return match;
        }
        return null;
    }

    private static Candidate createForNumber(String number, double numeric, String token,
            String context, String original, int ocrConfidence) {
        if (token != null && !token.trim().isEmpty()) {
            ScanUnitDictionary.Match match = ScanUnitDictionary.resolveAny(token, context);
            if (match != null && match.resolution != ScanUnitDictionary.Resolution.UNKNOWN) {
                return fromMatch(match, number, original, context, token, ocrConfidence);
            }
        }
        if (numeric >= 0 && numeric <= 1_000_000) {
            String message = token == null || token.trim().isEmpty()
                    ? "No unit was recognized. Choose the unit that matches this value."
                    : "The unit was not recognized. Choose a supported unit.";
            return new Candidate(ConversionConfig.TYPE_UNIT, number, "Metre",
                    Converter.LENGTH, "Number", number, original, Converter.LENGTH,
                    message, ocrConfidence,
                    ScanUnitDictionary.supportedOptions(ConversionConfig.TYPE_UNIT,
                            Converter.LENGTH),
                    true, false, 5);
        }
        return null;
    }

    private static Candidate fromMatch(ScanUnitDictionary.Match match, String number,
            String original, String context, String token, int ocrConfidence) {
        String category = match.category;
        String note = ConversionConfig.TYPE_UNIT.equals(match.type) ? category : null;
        int confidence = match.confidence;
        if (ocrConfidence >= 0) confidence = Math.min(confidence, ocrConfidence);
        boolean lowConfidence = match.canHandOff()
                && confidence >= 0 && confidence < LOW_CONFIDENCE;
        boolean needsConfirmation = !match.canHandOff() || lowConfidence;
        String issue = match.message;
        List<String> options = match.options;
        if (needsConfirmation && options.isEmpty()) {
            options = ScanUnitDictionary.supportedOptions(match.type, category);
        }
        if (needsConfirmation && issue.isEmpty()) {
            issue = "Low recognition confidence. Confirm the value and unit.";
        }
        return new Candidate(match.type, number, match.unit, note,
                ScanUnitDictionary.displayCategory(match.type, category),
                number + " " + match.unit, original, category, issue, confidence,
                options, needsConfirmation, lowConfidence, match.canHandOff() ? 50 : 20);
    }

    private static int confidenceFor(String text, int position,
            Map<String, Float> confidenceByLine, boolean corrected) {
        if (confidenceByLine == null || confidenceByLine.isEmpty()) return corrected ? 70 : -1;
        String line = lineContaining(text, text.substring(Math.min(position, text.length() - 1)));
        Float value = confidenceByLine.get(line);
        if (value == null) value = confidenceByLine.get(line.trim());
        if (value == null) return corrected ? 70 : -1;
        int percent = Math.round(value * 100);
        return corrected ? Math.min(percent, 70) : percent;
    }

    private static String unitTokenFromSuffix(String suffix, String context) {
        String trimmed = suffix.trim();
        if (trimmed.isEmpty()) return "";
        String[] words = trimmed.split("\\s+", 4);
        int limit = Math.min(3, words.length);
        StringBuilder phrase = new StringBuilder();
        for (int i = 0; i < limit; i++) {
            if (i > 0) phrase.append(' ');
            phrase.append(words[i]);
            ScanUnitDictionary.Match match =
                    ScanUnitDictionary.resolveAny(phrase.toString(), context);
            if (match != null && match.resolution != ScanUnitDictionary.Resolution.UNKNOWN) {
                return phrase.toString();
            }
        }
        return words[0];
    }

    private static List<String> defaultTargets(String type, String category, String source) {
        List<String> targets = new ArrayList<>(ScanUnitDictionary.supportedOptions(type, category));
        List<String> result = new ArrayList<>();
        for (String target : targets) {
            if (!target.equals(source) && !target.contains(" (") && result.size() < 7) {
                result.add(target);
            }
        }
        return result;
    }

    private static int count(String text, char target) {
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == target) n++;
        }
        return n;
    }

    private static String lineContaining(String text, String needle) {
        if (needle == null || needle.isEmpty()) return "";
        int at = text.indexOf(needle);
        if (at < 0) return "";
        int start = text.lastIndexOf('\n', at) + 1;
        int end = text.indexOf('\n', at);
        if (end < 0) end = text.length();
        return text.substring(start, end).trim();
    }
}
