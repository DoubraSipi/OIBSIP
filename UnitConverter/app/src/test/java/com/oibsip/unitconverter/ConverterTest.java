package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

public class ConverterTest {

    private static final double EPS = 1e-9;

    @Test
    public void lengthConversions() throws Exception {
        assertEquals(1500.0, Converter.convert(Converter.LENGTH, "Kilometre", "Metre", 1.5), EPS);
        assertEquals(1.609344, Converter.convert(Converter.LENGTH, "Mile", "Kilometre", 1.0), EPS);
        assertEquals(2.54, Converter.convert(Converter.LENGTH, "Inch", "Centimetre", 1.0), EPS);
        assertEquals(0.3048, Converter.convert(Converter.LENGTH, "Foot", "Metre", 1.0), EPS);
        assertEquals(0.9144, Converter.convert(Converter.LENGTH, "Yard", "Metre", 1.0), EPS);
    }

    @Test
    public void weightConversions() throws Exception {
        assertEquals(2.2046226218487757,
                Converter.convert(Converter.WEIGHT, "Kilogram", "Pound", 1.0), 1e-10);
        assertEquals(28.349523125,
                Converter.convert(Converter.WEIGHT, "Ounce", "Gram", 1.0), 1e-10);
        assertEquals(0.001, Converter.convert(Converter.WEIGHT, "Gram", "Kilogram", 1.0), EPS);
    }

    @Test
    public void volumeConversions() throws Exception {
        assertEquals(1000.0, Converter.convert(Converter.VOLUME, "Litre", "Millilitre", 1.0), EPS);
        assertEquals(3.785411784,
                Converter.convert(Converter.VOLUME, "US gallon", "Litre", 1.0), EPS);
        assertEquals(236.5882365,
                Converter.convert(Converter.VOLUME, "US cup", "Millilitre", 1.0), EPS);
    }

    @Test
    public void temperatureConversions() throws Exception {
        assertEquals(212.0, Converter.convert(Converter.TEMPERATURE, "Celsius", "Fahrenheit", 100), EPS);
        assertEquals(0.0, Converter.convert(Converter.TEMPERATURE, "Fahrenheit", "Celsius", 32), EPS);
        assertEquals(0.0, Converter.convert(Converter.TEMPERATURE, "Kelvin", "Celsius", 273.15), EPS);
        assertEquals(273.15, Converter.convert(Converter.TEMPERATURE, "Celsius", "Kelvin", 0), EPS);
    }

    @Test
    public void invalidTemperaturesAreRejected() {
        assertConversionFails(Converter.TEMPERATURE, "Kelvin", "Celsius", -1);
        assertConversionFails(Converter.TEMPERATURE, "Celsius", "Kelvin", -300);
    }

    @Test
    public void unknownCategoryAndUnitAreRejected() {
        assertConversionFails("Unknown", "Metre", "Foot", 1);
        assertConversionFails(Converter.LENGTH, "Lightyear", "Metre", 1);
    }

    @Test
    public void automaticFormatting() {
        assertEquals("1234.5678", Converter.formatResult(1234.5678, 4, SettingsManager.FORMAT_AUTOMATIC));
        assertEquals("1E-5", Converter.formatResult(0.00001, 4, SettingsManager.FORMAT_AUTOMATIC));
        assertEquals("0", Converter.formatResult(0.0, 4, SettingsManager.FORMAT_AUTOMATIC));
    }

    @Test
    public void fixedFormattingRespectsPrecision() {
        assertEquals("1.10", Converter.formatResult(1.1, 2, SettingsManager.FORMAT_FIXED));
        assertEquals("2.35", Converter.formatResult(2.345, 2, SettingsManager.FORMAT_FIXED));
        assertEquals("42", Converter.formatResult(42.4, 0, SettingsManager.FORMAT_FIXED));
    }

    @Test
    public void invalidResultsAreHandled() {
        assertEquals("Invalid result",
                Converter.formatResult(Double.NaN, 4, SettingsManager.FORMAT_AUTOMATIC));
        assertEquals("Invalid result",
                Converter.formatResult(Double.POSITIVE_INFINITY, 4, SettingsManager.FORMAT_FIXED));
    }

    private void assertConversionFails(String category, String from, String to, double value) {
        try {
            Converter.convert(category, from, to, value);
            fail("Expected ConversionException for " + category + " " + from + " -> " + to);
        } catch (Converter.ConversionException expected) {
            // expected
        }
    }
}
