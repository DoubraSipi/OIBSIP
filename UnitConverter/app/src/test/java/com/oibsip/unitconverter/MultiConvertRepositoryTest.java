package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MultiConvertRepositoryTest {

    private static final long NOW = 1_700_000_000_000L;

    @Test
    public void unitConversionProducesIndependentResults() {
        List<MultiConvertRepository.Result> results = MultiConvertRepository.convertUnits(
                Converter.LENGTH, "Metre", 1.0,
                Arrays.asList("Kilometre", "Centimetre", "Foot", "Mile"),
                6, SettingsManager.FORMAT_AUTOMATIC);

        assertEquals(4, results.size());
        assertEquals("0.001", results.get(0).display);
        assertEquals("100", results.get(1).display);
        assertEquals("3.28084", results.get(2).display);
        assertEquals("0.000621", results.get(3).display);
        for (MultiConvertRepository.Result result : results) {
            assertEquals(MultiConvertRepository.Status.OK, result.status);
            assertTrue(result.available);
            assertNull(result.source);
            assertTrue(result.copyText.contains(" = "));
        }
    }

    @Test
    public void temperatureAndWeightUseExistingEngine() {
        List<MultiConvertRepository.Result> temps = MultiConvertRepository.convertUnits(
                Converter.TEMPERATURE, "Celsius", 100,
                Arrays.asList("Fahrenheit", "Kelvin"), 4, SettingsManager.FORMAT_FIXED);
        assertEquals("212.0000", temps.get(0).display);
        assertEquals("373.1500", temps.get(1).display);

        List<MultiConvertRepository.Result> weights = MultiConvertRepository.convertUnits(
                Converter.WEIGHT, "Kilogram", 1,
                Collections.singletonList("Pound"), 4, SettingsManager.FORMAT_AUTOMATIC);
        assertEquals("2.2046", weights.get(0).display);
    }

    @Test
    public void invalidUnitTargetIsReportedWithoutHidingOthers() {
        List<MultiConvertRepository.Result> results = MultiConvertRepository.convertUnits(
                Converter.LENGTH, "Metre", 1,
                Arrays.asList("Kilometre", "Parsec", "Foot"),
                4, SettingsManager.FORMAT_AUTOMATIC);

        assertEquals(3, results.size());
        assertEquals(MultiConvertRepository.Status.OK, results.get(0).status);
        assertEquals(MultiConvertRepository.Status.UNAVAILABLE, results.get(1).status);
        assertFalse(results.get(1).available);
        assertEquals("—", results.get(1).display);
        assertEquals(MultiConvertRepository.Status.OK, results.get(2).status);
    }

    @Test
    public void currencyConversionUsesQuotesPerTarget() {
        final Map<String, MultiConvertRepository.Quote> rates = new HashMap<>();
        rates.put("EUR", new MultiConvertRepository.Quote(0.9,
                MultiConvertRepository.SOURCE_LIVE, NOW));
        rates.put("GBP", new MultiConvertRepository.Quote(0.8,
                MultiConvertRepository.SOURCE_LIVE, NOW));
        MultiConvertRepository.QuoteLookup lookup = (from, to) -> rates.get(to);

        List<MultiConvertRepository.Result> results = MultiConvertRepository.convertCurrency(
                lookup, "USD", 100, Arrays.asList("EUR", "GBP", "JPY"),
                2, SettingsManager.FORMAT_FIXED, NOW);

        assertEquals(3, results.size());
        assertEquals("90.00", results.get(0).display);
        assertEquals("80.00", results.get(1).display);
        assertEquals(MultiConvertRepository.Status.UNAVAILABLE, results.get(2).status);
        assertEquals("JPY: rate unavailable", results.get(2).copyText);
    }

    @Test
    public void staleCachedRatesAreFlaggedWhileManualNeverAre() {
        long old = NOW - MultiConvertRepository.STALE_THRESHOLD_MS - 1;
        final Map<String, MultiConvertRepository.Quote> rates = new HashMap<>();
        rates.put("EUR", new MultiConvertRepository.Quote(0.9,
                MultiConvertRepository.SOURCE_CACHED, old));
        rates.put("GBP", new MultiConvertRepository.Quote(0.8,
                MultiConvertRepository.SOURCE_MANUAL, 0L));
        rates.put("CAD", new MultiConvertRepository.Quote(1.3,
                MultiConvertRepository.SOURCE_LIVE, old));
        MultiConvertRepository.QuoteLookup lookup = (from, to) -> rates.get(to);

        List<MultiConvertRepository.Result> results = MultiConvertRepository.convertCurrency(
                lookup, "USD", 10, Arrays.asList("EUR", "GBP", "CAD"),
                4, SettingsManager.FORMAT_AUTOMATIC, NOW);

        assertEquals(MultiConvertRepository.Status.STALE, results.get(0).status);
        assertEquals(MultiConvertRepository.SOURCE_CACHED, results.get(0).source);
        assertEquals(MultiConvertRepository.Status.OK, results.get(1).status);
        assertEquals(MultiConvertRepository.Status.OK, results.get(2).status);
        // Stale results still carry a usable value.
        assertEquals("9", results.get(0).display);
        assertTrue(results.get(0).available);
    }

    @Test
    public void staleThresholdBoundary() {
        long exactlyOld = NOW - MultiConvertRepository.STALE_THRESHOLD_MS;
        MultiConvertRepository.Quote fresh = new MultiConvertRepository.Quote(
                1.0, MultiConvertRepository.SOURCE_CACHED, exactlyOld);
        assertEquals(MultiConvertRepository.Status.OK,
                MultiConvertRepository.statusFor(fresh, NOW));

        MultiConvertRepository.Quote stale = new MultiConvertRepository.Quote(
                1.0, MultiConvertRepository.SOURCE_CACHED, exactlyOld - 1);
        assertEquals(MultiConvertRepository.Status.STALE,
                MultiConvertRepository.statusFor(stale, NOW));
    }

    @Test
    public void missingTimestampAndInvalidRatesAreHandled() {
        assertEquals(MultiConvertRepository.Status.STALE, MultiConvertRepository.statusFor(
                new MultiConvertRepository.Quote(1.0, MultiConvertRepository.SOURCE_CACHED, 0), NOW));
        assertEquals(MultiConvertRepository.Status.UNAVAILABLE,
                MultiConvertRepository.statusFor(null, NOW));

        final Map<String, MultiConvertRepository.Quote> rates = new HashMap<>();
        rates.put("BAD", new MultiConvertRepository.Quote(Double.NaN,
                MultiConvertRepository.SOURCE_LIVE, NOW));
        rates.put("ZERO", new MultiConvertRepository.Quote(0,
                MultiConvertRepository.SOURCE_LIVE, NOW));
        MultiConvertRepository.QuoteLookup lookup = (from, to) -> rates.get(to);

        List<MultiConvertRepository.Result> results = MultiConvertRepository.convertCurrency(
                lookup, "USD", 1, Arrays.asList("BAD", "ZERO", "MISSING"),
                4, SettingsManager.FORMAT_AUTOMATIC, NOW);
        for (MultiConvertRepository.Result result : results) {
            assertEquals(MultiConvertRepository.Status.UNAVAILABLE, result.status);
            assertFalse(result.available);
        }
    }

    @Test
    public void emptyInputsProduceEmptyResults() {
        assertTrue(MultiConvertRepository.convertUnits(Converter.LENGTH, "Metre", 1,
                null, 4, SettingsManager.FORMAT_AUTOMATIC).isEmpty());
        assertTrue(MultiConvertRepository.convertCurrency(null, "USD", 1,
                new ArrayList<String>(), 4, SettingsManager.FORMAT_AUTOMATIC, NOW).isEmpty());
    }
}
