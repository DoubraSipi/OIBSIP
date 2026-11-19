package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ScanRecognitionTest {

    @Test
    public void dictionaryMapsRequiredAliasesToAuthoritativeUnits() {
        assertUnit("m", Converter.LENGTH, "Metre");
        assertUnit("km", Converter.LENGTH, "Kilometre");
        assertUnit("cm", Converter.LENGTH, "Centimetre");
        assertUnit("mm", Converter.LENGTH, "Millimetre");
        assertUnit("mi", Converter.LENGTH, "Mile");
        assertUnit("ft", Converter.LENGTH, "Foot");
        assertUnit("in", Converter.LENGTH, "Inch");
        assertUnit("yd", Converter.LENGTH, "Yard");

        assertUnit("kg", Converter.WEIGHT, "Kilogram");
        assertUnit("g", Converter.WEIGHT, "Gram");
        assertUnit("mg", Converter.WEIGHT, "Milligram");
        assertUnit("lb", Converter.WEIGHT, "Pound");
        assertUnit("oz", Converter.WEIGHT, "Ounce");

        assertUnit("s", "Duration", "Seconds");
        assertUnit("sec", "Duration", "Seconds");
        assertUnit("min", "Duration", "Minutes");
        assertUnit("h", "Duration", "Hours");
        assertUnit("hr", "Duration", "Hours");
        assertUnit("d", "Duration", "Days");
        assertUnit("wk", "Duration", "Weeks");
        assertUnit("mo", "Duration", "Months");
        assertUnit("yr", "Duration", "Years");

        assertUnit("°C", Converter.TEMPERATURE, "Celsius");
        assertUnit("C", Converter.TEMPERATURE, "Celsius");
        assertUnit("°F", Converter.TEMPERATURE, "Fahrenheit");
        assertUnit("F", Converter.TEMPERATURE, "Fahrenheit");
        assertUnit("K", Converter.TEMPERATURE, "Kelvin");

        assertUnit("L", Converter.VOLUME, "Litre");
        assertUnit("ml", Converter.VOLUME, "Millilitre");
        assertUnit("m³", Converter.VOLUME, "Cubic metre");
        assertUnit("gal", Converter.VOLUME, "US gallon");

        assertRecognizedUnsupported("m²", "Area", "Square metre");
        assertRecognizedUnsupported("ha", "Area", "Hectare");
        assertRecognizedUnsupported("acre", "Area", "Acre");
    }

    @Test
    public void caseAndSpacingVariationsResolveWithoutChangingCategory() {
        assertEquals("Kilometre", ScanUnitDictionary.resolveUnit(" KM ").unit);
        assertEquals("Kilometre", ScanUnitDictionary.resolveUnit("K M").unit);
        assertEquals("Celsius", ScanUnitDictionary.resolveUnit("° C").unit);
        assertEquals("Millilitre", ScanUnitDictionary.resolveUnit("m l").unit);
        assertEquals("Minutes", ScanUnitDictionary.resolveUnit("MIN").unit);
    }

    @Test
    public void ambiguousSymbolsRequireConfirmation() {
        ScanUnitDictionary.Match dollar = ScanUnitDictionary.resolveCurrency("$", "");
        assertEquals(ScanUnitDictionary.Resolution.AMBIGUOUS, dollar.resolution);
        assertFalse(dollar.canHandOff());
        assertTrue(dollar.options.contains("USD"));
        assertTrue(dollar.options.contains("CAD"));
        assertTrue(dollar.options.contains("AUD"));

        ScanUnitDictionary.Match withContext = ScanUnitDictionary.resolveCurrency("$", "CAD $50");
        assertEquals(ScanUnitDictionary.Resolution.SUPPORTED, withContext.resolution);
        assertEquals("CAD", withContext.unit);

        assertEquals("CAD", ScanUnitDictionary.resolveCurrency("C$", "").unit);
        assertEquals("AUD", ScanUnitDictionary.resolveCurrency("A$", "").unit);
        assertEquals("NGN", ScanUnitDictionary.resolveCurrency("₦", "").unit);
        assertEquals("EUR", ScanUnitDictionary.resolveCurrency("€", "").unit);
        assertEquals("GBP", ScanUnitDictionary.resolveCurrency("£", "").unit);
        assertEquals("JPY", ScanUnitDictionary.resolveCurrency("¥", "").unit);
    }

    @Test
    public void metreAndMinuteStayDistinctAndUppercaseMIsNotMass() {
        assertEquals("Metre", ScanUnitDictionary.resolveUnit("m").unit);
        assertEquals("Minutes", ScanUnitDictionary.resolveUnit("min").unit);
        assertEquals(ScanUnitDictionary.Resolution.UNKNOWN,
                ScanUnitDictionary.resolveUnit("M").resolution);
        assertFalse(ScanUnitDictionary.isSupported(ConversionConfig.TYPE_UNIT,
                Converter.WEIGHT, "M"));
    }

    @Test
    public void unsupportedAliasesAreRecognizedButCannotBeHandedOff() {
        String[] aliases = {"t", "cm³", "m²", "km²", "cm²", "ha", "acre"};
        for (String alias : aliases) {
            ScanUnitDictionary.Match match = ScanUnitDictionary.resolveUnit(alias);
            assertNotNull("No dictionary entry for " + alias, match);
            assertEquals("Unexpected status for " + alias,
                    ScanUnitDictionary.Resolution.UNSUPPORTED, match.resolution);
            assertFalse(match.canHandOff());
            assertFalse(match.message.isEmpty());
        }
    }

    @Test
    public void ocrMistakesAndSpacingVariationsAreNormalized() {
        assertEquals("25 km", ScanParser.normalizeOcrText("25 Krn"));
        assertEquals("100 kg", ScanParser.normalizeOcrText("1O0 kg"));
        assertEquals("30 °C", ScanParser.normalizeOcrText("30 ° C"));
        assertEquals("5 km", ScanParser.normalizeOcrText("5 k m"));

        ScanParser.Candidate km = ScanParser.parse("25 Krn").get(0);
        assertEquals("Kilometre", km.source);
        assertEquals("25", km.value);
        assertTrue(km.needsConfirmation);

        ScanParser.Candidate temp = ScanParser.parse("30 ° C").get(0);
        assertEquals("Celsius", temp.source);
        assertEquals("30", temp.value);
    }

    @Test
    public void parsesDecimalsNegativesThousandsAndScientificNotation() {
        assertEquals("12.5", ScanParser.parse("12.5 km").get(0).value);
        assertEquals("-3.5", ScanParser.parse("-3.5 kg").get(0).value);
        assertEquals("5000", ScanParser.parse("₦5,000").get(0).value);

        ScanParser.Candidate scientific = ScanParser.parse("1.5e3 m").get(0);
        assertEquals("1.5e3", scientific.value);
        assertEquals("Metre", scientific.source);
        assertEquals(Converter.LENGTH, scientific.note);
    }

    @Test
    public void currencyAmbiguityIsExposedForReview() {
        ScanParser.Candidate dollar = ScanParser.parse("$5,000").get(0);
        assertEquals(ConversionConfig.TYPE_CURRENCY, dollar.type);
        assertEquals("5000", dollar.value);
        assertTrue(dollar.needsConfirmation);
        assertFalse(dollar.canHandOff());
        assertTrue(dollar.options.contains("USD"));
        assertTrue(dollar.options.contains("CAD"));

        ScanParser.Candidate confirmed = ScanParser.parse("$5,000 CAD").get(0);
        assertEquals("CAD", confirmed.source);
        assertTrue(confirmed.canHandOff());
    }

    @Test
    public void lowOcrConfidenceRequiresReview() throws Exception {
        Map<String, Float> confidence = new HashMap<>();
        confidence.put("5 kg", 0.25f);
        ScanParser.Candidate candidate = ScanParser.parse("5 kg", confidence).get(0);
        assertTrue(candidate.needsConfirmation);
        assertTrue(candidate.lowConfidence);
        assertFalse(candidate.canHandOff());
        assertTrue(candidate.canConfirmWithWarning());
        assertFalse(candidate.toConfigTargets().isEmpty());
        try {
            candidate.toConfig(4, SettingsManager.FORMAT_AUTOMATIC);
            fail("Low-confidence candidate must not become a handoff config");
        } catch (ConversionConfig.ValidationException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void supportedCandidateIdentifiesCategoryAndTargets() throws Exception {
        ScanParser.Candidate candidate = ScanParser.parse("150 cm").get(0);
        assertEquals("150", candidate.value);
        assertEquals("Centimetre", candidate.source);
        assertEquals(Converter.LENGTH, candidate.note);
        assertTrue(candidate.canHandOff());
        assertFalse(candidate.lowConfidence);
        assertFalse(candidate.needsConfirmation);

        ConversionConfig config = candidate.toConfig(4, SettingsManager.FORMAT_AUTOMATIC);
        assertEquals(ConversionConfig.TYPE_UNIT, config.getType());
        assertEquals("Centimetre", config.getSource());
        assertEquals(Converter.LENGTH, config.getNote());
        assertTrue(config.getTargets().contains("Metre"));
        assertFalse(config.getTargets().contains("Centimetre"));
    }

    @Test
    public void handoffRejectsInvalidAndUnsupportedData() {
        assertEquals(null, ConversionHandoff.create(ConversionConfig.TYPE_UNIT,
                Converter.LENGTH, "Kilometre", "not a number", "", 1f,
                4, SettingsManager.FORMAT_AUTOMATIC, null));
        assertEquals(null, ConversionHandoff.create(ConversionConfig.TYPE_UNIT,
                Converter.LENGTH, "Parsec", "5", "", 1f,
                4, SettingsManager.FORMAT_AUTOMATIC, null));
        assertEquals(null, ConversionHandoff.create("UNKNOWN", Converter.LENGTH,
                "Metre", "5", "", 1f, 4, SettingsManager.FORMAT_AUTOMATIC, null));
    }

    @Test
    public void handoffBuildsValidatedConfigFromRecognizedCandidate() {
        ScanParser.Candidate candidate = ScanParser.parse("5 kg").get(0);
        ConversionHandoff handoff = ConversionHandoff.create(candidate.type, candidate.category,
                candidate.source, candidate.value, "5 kg", 1f,
                4, SettingsManager.FORMAT_AUTOMATIC, candidate.toConfigTargets());
        assertNotNull(handoff);
        assertEquals(ConversionConfig.TYPE_UNIT, handoff.getType());
        assertEquals("Kilogram", handoff.getSource());
        assertEquals("5", handoff.getValue());

        ConversionConfig config = handoff.toConfig();
        assertNotNull(config);
        assertEquals("Kilogram", config.getSource());
        assertEquals("5", config.getValue());
        assertTrue(config.getTargets().contains("Gram"));
    }

    private static void assertRecognizedUnsupported(String alias, String expectedCategory,
            String expectedUnit) {
        ScanUnitDictionary.Match match = ScanUnitDictionary.resolveUnit(alias);
        assertNotNull("No dictionary entry for " + alias, match);
        assertEquals(expectedCategory, match.category);
        assertEquals(expectedUnit, match.unit);
        assertEquals(ScanUnitDictionary.Resolution.UNSUPPORTED, match.resolution);
    }

    private static void assertUnit(String alias, String expectedCategory, String expectedUnit) {
        ScanUnitDictionary.Match match = ScanUnitDictionary.resolveUnit(alias);
        assertNotNull("No dictionary entry for " + alias, match);
        assertEquals("Category mismatch for " + alias, expectedCategory, match.category);
        assertEquals("Unit mismatch for " + alias, expectedUnit, match.unit);
        assertEquals("Not supported: " + alias,
                ScanUnitDictionary.Resolution.SUPPORTED, match.resolution);
        assertTrue("Engine mismatch for " + alias,
                ScanUnitDictionary.isSupported(match.type, match.category, match.unit));
    }
}
