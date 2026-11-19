package com.oibsip.unitconverter;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Converter {

    public static final String LENGTH = "Length";
    public static final String WEIGHT = "Weight";
    public static final String TEMPERATURE = "Temperature";
    public static final String VOLUME = "Volume";

    private static final Map<String, Double> LENGTH_TO_METRE = new LinkedHashMap<>();
    private static final Map<String, Double> WEIGHT_TO_KG = new LinkedHashMap<>();
    private static final Map<String, Double> VOLUME_TO_LITRE = new LinkedHashMap<>();

    static {
        LENGTH_TO_METRE.put("Metre", 1.0);
        LENGTH_TO_METRE.put("Kilometre", 1000.0);
        LENGTH_TO_METRE.put("Centimetre", 0.01);
        LENGTH_TO_METRE.put("Millimetre", 0.001);
        LENGTH_TO_METRE.put("Mile", 1609.344);
        LENGTH_TO_METRE.put("Yard", 0.9144);
        LENGTH_TO_METRE.put("Foot", 0.3048);
        LENGTH_TO_METRE.put("Inch", 0.0254);

        WEIGHT_TO_KG.put("Kilogram", 1.0);
        WEIGHT_TO_KG.put("Gram", 0.001);
        WEIGHT_TO_KG.put("Milligram", 0.000001);
        WEIGHT_TO_KG.put("Pound", 0.45359237);
        WEIGHT_TO_KG.put("Ounce", 0.028349523125);

        VOLUME_TO_LITRE.put("Litre", 1.0);
        VOLUME_TO_LITRE.put("Millilitre", 0.001);
        VOLUME_TO_LITRE.put("US gallon", 3.785411784);
        VOLUME_TO_LITRE.put("US cup", 0.2365882365);
        VOLUME_TO_LITRE.put("Cubic metre", 1000.0);
    }

    public static List<String> getCategories() {
        return Arrays.asList(LENGTH, WEIGHT, TEMPERATURE, VOLUME);
    }

    public static List<String> getUnits(String category) {
        switch (category) {
            case LENGTH:
                return Arrays.asList("Metre", "Kilometre", "Centimetre", "Millimetre", "Mile", "Yard", "Foot", "Inch");
            case WEIGHT:
                return Arrays.asList("Kilogram", "Gram", "Milligram", "Pound", "Ounce");
            case TEMPERATURE:
                return Arrays.asList("Celsius", "Fahrenheit", "Kelvin");
            case VOLUME:
                return Arrays.asList("Litre", "Millilitre", "US gallon", "US cup", "Cubic metre");
            default:
                return Arrays.asList();
        }
    }

    public static class ConversionException extends Exception {
        public ConversionException(String message) {
            super(message);
        }
    }

    public static double convert(String category, String fromUnit, String toUnit, double value) throws ConversionException {
        if (TEMPERATURE.equals(category)) {
            return convertTemperature(fromUnit, toUnit, value);
        }

        double inBase;
        double result;
        switch (category) {
            case LENGTH:
                inBase = value * getFactor(LENGTH_TO_METRE, fromUnit);
                result = inBase / getFactor(LENGTH_TO_METRE, toUnit);
                break;
            case WEIGHT:
                inBase = value * getFactor(WEIGHT_TO_KG, fromUnit);
                result = inBase / getFactor(WEIGHT_TO_KG, toUnit);
                break;
            case VOLUME:
                inBase = value * getFactor(VOLUME_TO_LITRE, fromUnit);
                result = inBase / getFactor(VOLUME_TO_LITRE, toUnit);
                break;
            default:
                throw new ConversionException("Unknown category.");
        }
        return result;
    }

    private static double getFactor(Map<String, Double> map, String unit) throws ConversionException {
        Double factor = map.get(unit);
        if (factor == null) {
            throw new ConversionException("Unsupported unit: " + unit);
        }
        return factor;
    }

    private static double convertTemperature(String fromUnit, String toUnit, double value) throws ConversionException {
        double celsius;
        switch (fromUnit) {
            case "Celsius":
                celsius = value;
                break;
            case "Fahrenheit":
                celsius = (value - 32.0) * 5.0 / 9.0;
                break;
            case "Kelvin":
                if (value < 0) {
                    throw new ConversionException("Kelvin cannot be below 0.");
                }
                celsius = value - 273.15;
                break;
            default:
                throw new ConversionException("Unsupported temperature unit.");
        }

        switch (toUnit) {
            case "Celsius":
                return celsius;
            case "Fahrenheit":
                return celsius * 9.0 / 5.0 + 32.0;
            case "Kelvin":
                double kelvin = celsius + 273.15;
                if (kelvin < 0) {
                    throw new ConversionException("Resulting Kelvin value cannot be below 0.");
                }
                return kelvin;
            default:
                throw new ConversionException("Unsupported temperature unit.");
        }
    }

    public static String formatResult(double value) {
        return formatResult(value, 4, SettingsManager.FORMAT_AUTOMATIC);
    }

    public static String formatResult(double value, int precision, String formatMode) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "Invalid result";
        }
        if (precision < 0) precision = 0;
        if (precision > 10) precision = 10;

        double abs = Math.abs(value);
        DecimalFormat df;
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);

        if (SettingsManager.FORMAT_FIXED.equals(formatMode)) {
            StringBuilder pattern = new StringBuilder("0");
            if (precision > 0) {
                pattern.append(".");
                for (int i = 0; i < precision; i++) pattern.append("0");
            }
            df = new DecimalFormat(pattern.toString(), symbols);
        } else {
            if (abs != 0 && (abs >= 1_000_000_000 || abs < 0.0001)) {
                StringBuilder pattern = new StringBuilder("0.");
                for (int i = 0; i < precision; i++) pattern.append("#");
                pattern.append("E0");
                df = new DecimalFormat(pattern.toString(), symbols);
            } else {
                StringBuilder pattern = new StringBuilder("0");
                if (precision > 0) {
                    pattern.append(".");
                    for (int i = 0; i < precision; i++) pattern.append("#");
                }
                df = new DecimalFormat(pattern.toString(), symbols);
            }
        }

        df.setRoundingMode(RoundingMode.HALF_UP);
        df.setGroupingUsed(false);
        String formatted = df.format(value);
        if (formatted.equals("-0") || formatted.equals("-0.0")) {
            formatted = formatted.replace("-0", "0");
        }
        return formatted;
    }
}
