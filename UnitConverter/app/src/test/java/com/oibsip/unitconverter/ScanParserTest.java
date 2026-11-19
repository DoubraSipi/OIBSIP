package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class ScanParserTest {

    @Test
    public void parsesUnitWithLatinAlias() throws Exception {
        List<ScanParser.Candidate> candidates = ScanParser.parse("Distance: 12.5 km to miles");
        assertFalse(candidates.isEmpty());
        ScanParser.Candidate first = candidates.get(0);
        assertEquals(ConversionConfig.TYPE_UNIT, first.type);
        assertEquals("12.5", first.value);
        assertEquals("Kilometre", first.source);
        assertEquals(Converter.LENGTH, first.note);
        ConversionConfig config = first.toConfig(4, SettingsManager.FORMAT_AUTOMATIC);
        assertEquals(ConversionConfig.TYPE_UNIT, config.getType());
        assertEquals("Kilometre", config.getSource());
        assertTrue(config.getTargets().contains("Mile"));
        assertFalse(config.getTargets().contains("Kilometre"));
    }

    @Test
    public void parsesCurrencyCodeAndSymbol() throws Exception {
        ScanParser.Candidate code = ScanParser.parse("Total: 1,250.75 USD").get(0);
        assertEquals(ConversionConfig.TYPE_CURRENCY, code.type);
        assertEquals("1250.75", code.value);
        assertEquals("USD", code.source);

        ScanParser.Candidate prefixed = ScanParser.parse("Amount $250").get(0);
        assertEquals("USD", prefixed.source);
        assertEquals("250", prefixed.value);

        ScanParser.Candidate symbol = ScanParser.fromSymbolAndNumber("€", "99.90");
        assertNotNull(symbol);
        assertEquals("EUR", symbol.source);
        assertEquals("99.90", symbol.value);
        assertEquals("EUR", symbol.toConfig(2, SettingsManager.FORMAT_FIXED).getSource());
    }

    @Test
    public void parsesTemperatureAndDuration() throws Exception {
        ScanParser.Candidate temp = ScanParser.parse("Temperature 100 °C").get(0);
        assertEquals(Converter.TEMPERATURE, temp.note);
        assertEquals("Celsius", temp.source);
        assertEquals("100", temp.value);

        ScanParser.Candidate duration = ScanParser.parse("Elapsed 02:30:00").get(0);
        assertEquals(ConversionConfig.TYPE_TIME, duration.type);
        assertEquals("Hours", duration.source);
        assertEquals("2.5", duration.value);
        assertEquals("Hours", duration.toConfig(4, SettingsManager.FORMAT_AUTOMATIC).getSource());
    }

    @Test
    public void ranksRecognizedUnitsAboveBareNumbers() {
        List<ScanParser.Candidate> candidates = ScanParser.parse("42\n\n5 kg");
        assertFalse(candidates.isEmpty());
        ScanParser.Candidate best = candidates.get(0);
        assertEquals("5", best.value);
        assertEquals("Kilogram", best.source);
        assertEquals(Converter.WEIGHT, best.note);
    }

    @Test
    public void normalizeNumberHandlesOcrSeparators() {
        assertEquals("1250", ScanParser.normalizeNumber("1,250"));
        assertEquals("1250.75", ScanParser.normalizeNumber("1,250.75"));
        assertEquals("0.5", ScanParser.normalizeNumber("0,5"));
        assertEquals("-3.14", ScanParser.normalizeNumber("−3.14".replace('−', '-')));
        assertEquals("1000000", ScanParser.normalizeNumber("1 000 000"));
        assertEquals(null, ScanParser.normalizeNumber("abc"));
        assertEquals(null, ScanParser.normalizeNumber(""));
    }

    @Test
    public void cleanForReviewReplacesOcrArtifacts() {
        assertEquals("12-34 kg", ScanParser.cleanForReview("12\u201334 kg\u200b"));
        assertEquals("100 °C", ScanParser.cleanForReview("100\u00a0°C"));
        assertEquals("", ScanParser.cleanForReview(null));
    }

    @Test
    public void emptyOrUnreadableTextYieldsNoCandidates() {
        assertTrue(ScanParser.parse(null).isEmpty());
        assertTrue(ScanParser.parse("   \n  ").isEmpty());
        assertTrue(ScanParser.parse("no numbers here at all").isEmpty());
        assertTrue(ScanParser.parse("•••• ••••").isEmpty());
    }

    @Test
    public void candidatesAreDeduplicated() {
        List<ScanParser.Candidate> candidates = ScanParser.parse("5 km 5 km 5 km");
        int matches = 0;
        for (ScanParser.Candidate c : candidates) {
            if ("5".equals(c.value) && "Kilometre".equals(c.source)) matches++;
        }
        assertEquals(1, matches);
    }

    @Test
    public void allAliasesProduceValidConfigs() {
        String[] snippets = {
                "10 m", "10 meters", "10 cm", "10 mm", "10 mi", "10 ft", "10 in", "10 yd",
                "10 kg", "10 g", "10 mg", "10 lb", "10 oz",
                "10 l", "10 ml", "10 liters", "10 milliliters",
                "10 c", "10 f", "10 k", "10 celsius", "10 fahrenheit", "10 kelvin",
                "10 s", "10 min", "10 h", "10 days", "10 weeks", "10 months", "10 years"
        };
        for (String snippet : snippets) {
            List<ScanParser.Candidate> parsed = ScanParser.parse(snippet);
            assertFalse("No candidate for: " + snippet, parsed.isEmpty());
            try {
                ScanParser.Candidate candidate = parsed.get(0);
                assertNotNull("Invalid config for: " + snippet,
                        candidate.toConfig(4, SettingsManager.FORMAT_AUTOMATIC));
            } catch (Exception e) {
                assertTrue("Invalid config for " + snippet + ": " + e.getMessage(), false);
            }
        }
    }
}
