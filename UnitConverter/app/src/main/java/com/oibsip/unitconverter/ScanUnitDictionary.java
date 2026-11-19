package com.oibsip.unitconverter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Central, category-aware unit and currency dictionary for Scan-to-Convert.
 *
 * <p>The conversion engines remain authoritative: an alias only becomes a
 * supported match when its canonical ID is present in {@link Converter},
 * {@link TimeConverter} or {@link CurrencyData}. Aliases for units this app
 * does not convert are still recognized, but are reported as unsupported so
 * the review screen can ask for a supported alternative instead of silently
 * creating an invalid handoff.</p>
 */
public final class ScanUnitDictionary {

    public enum Resolution {
        SUPPORTED,
        AMBIGUOUS,
        UNSUPPORTED,
        UNKNOWN
    }

    /** Result of interpreting one recognized unit token. */
    public static final class Match {
        public final String normalizedToken;
        public final String type;
        public final String category;
        public final String unit;
        public final Resolution resolution;
        public final int confidence;
        public final String message;
        public final List<String> options;

        Match(String normalizedToken, String type, String category, String unit,
                Resolution resolution, int confidence, String message, List<String> options) {
            this.normalizedToken = normalizedToken;
            this.type = type;
            this.category = category;
            this.unit = unit;
            this.resolution = resolution;
            this.confidence = confidence;
            this.message = message;
            this.options = Collections.unmodifiableList(new ArrayList<>(options));
        }

        public boolean canHandOff() {
            return resolution == Resolution.SUPPORTED;
        }
    }

    private static final class Entry {
        final String type;
        final String category;
        final String unit;
        final boolean supported;
        final String message;

        Entry(String type, String category, String unit, boolean supported, String message) {
            this.type = type;
            this.category = category;
            this.unit = unit;
            this.supported = supported;
            this.message = message;
        }
    }

    private static final Pattern CURRENCY_CODE = Pattern.compile(
            "(?<![\\p{L}])[A-Za-z]{3}(?![\\p{L}])");
    private static final Pattern SUPERSCRIPT = Pattern.compile("[\\u00b2\\u00b3\\u2070-\\u2079]");

    private static final Map<String, Entry> UNIT_ENTRIES = buildUnitEntries();
    private static final Map<String, List<String>> CURRENCY_SYMBOLS = buildCurrencySymbols();

    private ScanUnitDictionary() {
    }

    /** Resolves a length/weight/temperature/volume/duration unit alias. */
    public static Match resolveUnit(String token) {
        if (token == null || token.trim().isEmpty()) return unknown("");
        String raw = token.trim();

        // Bare uppercase M is deliberately not treated as a mass unit (or any
        // other supported unit): OCR commonly produces it from unclear text.
        if ("M".equals(raw)) {
            return new Match(raw, ConversionConfig.TYPE_UNIT, Converter.LENGTH, "",
                    Resolution.UNKNOWN, 0,
                    "Uppercase “M” alone is ambiguous. Choose a supported unit.",
                    Collections.<String>emptyList());
        }

        String key = normalizeKey(raw);
        Entry entry = UNIT_ENTRIES.get(key);
        if (entry == null) return null;
        int confidence = raw.toLowerCase(Locale.US).contains("rn") ? 72 : 100;
        List<String> options = entry.supported
                ? Collections.<String>emptyList()
                : supportedOptions(entry.type, entry.category);
        return new Match(key, entry.type, entry.category, entry.unit,
                entry.supported ? Resolution.SUPPORTED : Resolution.UNSUPPORTED,
                entry.supported ? confidence : 60,
                entry.supported ? "" : entry.message, options);
    }

    /**
     * Resolves a currency symbol or ISO code. Symbols shared by several
     * supported currencies are ambiguous unless nearby text identifies one.
     */
    public static Match resolveCurrency(String token, String context) {
        if (token == null || token.trim().isEmpty()) return unknown("");
        String raw = token.trim();
        String key = normalizeCurrencyKey(raw);

        Currency direct = CurrencyData.find(key);
        if (direct != null && isSupportedCurrency(direct.code)) {
            return supported(key, ConversionConfig.TYPE_CURRENCY, "Currency",
                    direct.code, 100);
        }

        List<String> candidates = CURRENCY_SYMBOLS.get(key);
        if (candidates == null || candidates.isEmpty()) return null;
        List<String> supported = new ArrayList<>();
        for (String code : candidates) {
            if (isSupportedCurrency(code)) supported.add(code);
        }
        if (supported.isEmpty()) {
            return new Match(key, ConversionConfig.TYPE_CURRENCY, "Currency", "",
                    Resolution.UNSUPPORTED, 50,
                    "That currency is not supported by this app.",
                    allCurrencyCodes());
        }

        String contextCode = findContextCurrency(context);
        if (contextCode != null && supported.contains(contextCode)) {
            return supported(key, ConversionConfig.TYPE_CURRENCY, "Currency",
                    contextCode, 92);
        }

        if (supported.size() == 1) {
            return supported(key, ConversionConfig.TYPE_CURRENCY, "Currency",
                    supported.get(0), 95);
        }

        List<String> choices = new ArrayList<>(supported);
        if (contextCode != null && !choices.contains(contextCode)) {
            choices.add(0, contextCode);
        }
        return new Match(key, ConversionConfig.TYPE_CURRENCY, "Currency",
                supported.get(0), Resolution.AMBIGUOUS, 45,
                "This symbol could mean more than one supported currency. Confirm which one to use.",
                choices);
    }

    /** Resolves either a unit alias or a currency token. */
    public static Match resolveAny(String token, String context) {
        Match unit = resolveUnit(token);
        if (unit != null && unit.resolution != Resolution.UNKNOWN) return unit;
        Match currency = resolveCurrency(token, context);
        return currency != null ? currency : unit;
    }

    /** Canonical options the user may choose when a token is uncertain. */
    public static List<String> supportedOptions(String type, String category) {
        if (ConversionConfig.TYPE_CURRENCY.equals(type)) {
            return allCurrencyCodes();
        }
        if (ConversionConfig.TYPE_TIME.equals(type)) {
            return new ArrayList<>(TimeConverter.getUnits());
        }
        if (ConversionConfig.TYPE_UNIT.equals(type) && Converter.getCategories().contains(category)) {
            return new ArrayList<>(Converter.getUnits(category));
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String engineCategory : Converter.getCategories()) {
            unique.addAll(Converter.getUnits(engineCategory));
        }
        return new ArrayList<>(unique);
    }

    /** True when the exact canonical unit/code can be used by the converters. */
    public static boolean isSupported(String type, String category, String source) {
        if (source == null || source.trim().isEmpty()) return false;
        String value = source.trim();
        if (ConversionConfig.TYPE_CURRENCY.equals(type)) return isSupportedCurrency(value);
        if (ConversionConfig.TYPE_TIME.equals(type)) return TimeConverter.getUnits().contains(value);
        if (ConversionConfig.TYPE_UNIT.equals(type) && Converter.getCategories().contains(category)) {
            return Converter.getUnits(category).contains(value);
        }
        return false;
    }

    /** Human-readable category used by the recognition review screen. */
    public static String displayCategory(String type, String category) {
        if (ConversionConfig.TYPE_CURRENCY.equals(type)) return "Currency";
        if (ConversionConfig.TYPE_TIME.equals(type)) return "Duration";
        return category == null || category.trim().isEmpty() ? "Unknown" : category;
    }

    /** Normalizes spelling/spacing artifacts that occur in unit tokens. */
    static String normalizeKey(String token) {
        String value = token == null ? "" : token.trim();
        value = value.replace('\u00b0', ' ');
        value = value.replace('\u00ba', ' ');
        value = value.replace('\u00b2', '2').replace('\u00b3', '3');
        value = value.replace('\u2070', '0').replace('\u2071', '1')
                .replace('\u2074', '4').replace('\u2075', '5')
                .replace('\u2076', '6').replace('\u2077', '7')
                .replace('\u2078', '8').replace('\u2079', '9');
        value = value.replaceAll("\\s+", "");
        value = value.replaceAll("(?i)krn", "km");
        return value.toLowerCase(Locale.US);
    }

    private static String normalizeCurrencyKey(String token) {
        return (token == null ? "" : token.trim())
                .replace('\u00a0', ' ')
                .replaceAll("\\s+", "")
                .toUpperCase(Locale.US);
    }

    private static Match unknown(String token) {
        return new Match(token, "", "", "", Resolution.UNKNOWN, 0,
                "Not recognized. Enter or choose a supported unit.",
                Collections.<String>emptyList());
    }

    private static Match supported(String token, String type, String category, String unit,
            int confidence) {
        return new Match(token, type, category, unit, Resolution.SUPPORTED, confidence,
                "", Collections.<String>emptyList());
    }

    private static List<String> allCurrencyCodes() {
        List<String> codes = new ArrayList<>();
        for (Currency currency : CurrencyData.getCurrencies()) {
            codes.add(currency.code);
        }
        return codes;
    }

    private static boolean isSupportedCurrency(String code) {
        return CurrencyData.find(code) != null;
    }

    private static String findContextCurrency(String context) {
        if (context == null || context.trim().isEmpty()) return null;
        Set<String> found = new LinkedHashSet<>();
        Matcher codes = CURRENCY_CODE.matcher(context);
        while (codes.find()) {
            Currency currency = CurrencyData.find(codes.group());
            if (currency != null && isSupportedCurrency(currency.code)) found.add(currency.code);
        }
        String lower = context.toLowerCase(Locale.US);
        for (Currency currency : CurrencyData.getCurrencies()) {
            if (lower.contains(currency.name.toLowerCase(Locale.US))) found.add(currency.code);
        }
        return found.size() == 1 ? found.iterator().next() : null;
    }

    private static Map<String, Entry> buildUnitEntries() {
        Map<String, Entry> map = new LinkedHashMap<>();
        addSupportedUnit(map, Converter.LENGTH, "Metre",
                "m", "meter", "meters", "metre", "metres");
        addSupportedUnit(map, Converter.LENGTH, "Kilometre",
                "km", "kilometer", "kilometers", "kilometre", "kilometres");
        addSupportedUnit(map, Converter.LENGTH, "Centimetre",
                "cm", "centimeter", "centimeters", "centimetre", "centimetres");
        addSupportedUnit(map, Converter.LENGTH, "Millimetre",
                "mm", "millimeter", "millimeters", "millimetre", "millimetres");
        addSupportedUnit(map, Converter.LENGTH, "Mile", "mi", "mile", "miles");
        addSupportedUnit(map, Converter.LENGTH, "Foot", "ft", "foot", "feet");
        addSupportedUnit(map, Converter.LENGTH, "Inch", "in", "inch", "inches");
        addSupportedUnit(map, Converter.LENGTH, "Yard", "yd", "yard", "yards");

        addSupportedUnit(map, Converter.WEIGHT, "Kilogram",
                "kg", "kilogram", "kilograms", "kilo", "kilos");
        addSupportedUnit(map, Converter.WEIGHT, "Gram", "g", "gram", "grams");
        addSupportedUnit(map, Converter.WEIGHT, "Milligram", "mg", "milligram", "milligrams");
        addSupportedUnit(map, Converter.WEIGHT, "Pound", "lb", "lbs", "pound", "pounds");
        addSupportedUnit(map, Converter.WEIGHT, "Ounce", "oz", "ounce", "ounces");

        addSupportedUnit(map, Converter.TEMPERATURE, "Celsius",
                "c", "°c", "degc", "celcius", "celsius");
        addSupportedUnit(map, Converter.TEMPERATURE, "Fahrenheit",
                "f", "°f", "degf", "fahrenheit");
        addSupportedUnit(map, Converter.TEMPERATURE, "Kelvin", "k", "kelvin");

        addSupportedUnit(map, Converter.VOLUME, "Litre",
                "l", "litre", "litres", "liter", "liters");
        addSupportedUnit(map, Converter.VOLUME, "Millilitre",
                "ml", "millilitre", "millilitres", "milliliter", "milliliters");
        addSupportedUnit(map, Converter.VOLUME, "US gallon",
                "gal", "gallon", "gallons", "usgallon", "usgal");
        addSupportedUnit(map, Converter.VOLUME, "Cubic metre",
                "m³", "m3", "cubicmetre", "cubicmeter", "cu.m");

        addSupportedDuration(map, "Milliseconds", "ms", "millisecond", "milliseconds");
        addSupportedDuration(map, "Seconds", "s", "sec", "secs", "second", "seconds");
        addSupportedDuration(map, "Minutes", "min", "mins", "minute", "minutes");
        addSupportedDuration(map, "Hours", "h", "hr", "hrs", "hour", "hours");
        addSupportedDuration(map, "Days", "d", "day", "days");
        addSupportedDuration(map, "Weeks", "wk", "wks", "week", "weeks");
        addSupportedDuration(map, "Months", "mo", "mos", "month", "months");
        addSupportedDuration(map, "Years", "yr", "yrs", "year", "years");

        // Recognized for review, but deliberately not converted because the
        // existing engine has no matching unit/category.
        addUnsupportedUnit(map, Converter.WEIGHT, "Metric tonne",
                "Metric tonne is not supported. Choose Kilogram, Gram or another supported weight unit.",
                "t", "ton", "tons", "tonne", "tonnes", "metricton", "metrictonne");
        addUnsupportedUnit(map, Converter.VOLUME, "Cubic centimetre",
                "Cubic centimetre is not supported. Choose Millilitre or another supported volume unit.",
                "cm³", "cm3", "cubiccentimetre", "cubiccentimeter", "cc");
        addUnsupportedUnit(map, "Area", "Square metre",
                "Area conversions are not supported by this app. Enter a supported unit instead.",
                "m²", "m2", "squaremetre", "squaremeter");
        addUnsupportedUnit(map, "Area", "Square kilometre",
                "Area conversions are not supported by this app. Enter a supported unit instead.",
                "km²", "km2", "squarekilometre", "squarekilometer");
        addUnsupportedUnit(map, "Area", "Square centimetre",
                "Area conversions are not supported by this app. Enter a supported unit instead.",
                "cm²", "cm2", "squarecentimetre", "squarecentimeter");
        addUnsupportedUnit(map, "Area", "Hectare",
                "Area conversions are not supported by this app. Enter a supported unit instead.",
                "ha", "hectare", "hectares");
        addUnsupportedUnit(map, "Area", "Acre",
                "Area conversions are not supported by this app. Enter a supported unit instead.",
                "acre", "acres");
        return Collections.unmodifiableMap(map);
    }

    private static void addSupportedUnit(Map<String, Entry> map, String category,
            String canonical, String... aliases) {
        Entry entry = new Entry(ConversionConfig.TYPE_UNIT, category, canonical,
                Converter.getCategories().contains(category)
                        && Converter.getUnits(category).contains(canonical),
                "That unit is not supported by this app.");
        putAliases(map, entry, aliases);
    }

    private static void addSupportedDuration(Map<String, Entry> map,
            String canonical, String... aliases) {
        Entry entry = new Entry(ConversionConfig.TYPE_TIME, "Duration", canonical,
                TimeConverter.getUnits().contains(canonical),
                "That duration unit is not supported by this app.");
        putAliases(map, entry, aliases);
    }

    private static void addUnsupportedUnit(Map<String, Entry> map, String category,
            String canonical, String message, String... aliases) {
        putAliases(map, new Entry(ConversionConfig.TYPE_UNIT, category, canonical,
                false, message), aliases);
    }

    private static void putAliases(Map<String, Entry> map, Entry entry, String... aliases) {
        for (String alias : aliases) {
            String key = normalizeKey(alias);
            Entry previous = map.get(key);
            // Never let a later unsupported alias shadow a supported one.
            if (previous == null || !previous.supported) map.put(key, entry);
        }
    }

    private static Map<String, List<String>> buildCurrencySymbols() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("₦", Collections.singletonList("NGN"));
        map.put("€", Collections.singletonList("EUR"));
        map.put("£", Collections.singletonList("GBP"));
        map.put("¥", Collections.singletonList("JPY"));
        map.put("₹", Collections.singletonList("INR"));
        map.put("C$", Collections.singletonList("CAD"));
        map.put("A$", Collections.singletonList("AUD"));
        map.put("$", Arrays.asList("USD", "CAD", "AUD"));
        return Collections.unmodifiableMap(map);
    }
}
