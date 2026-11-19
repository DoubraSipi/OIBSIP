package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ConversionConfigTest {

    @Test
    public void unitConfigRoundTrips() throws Exception {
        ConversionConfig config = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("12.5")
                .source("Metre")
                .targets(Arrays.asList("Kilometre", "Foot", "Inch"))
                .precision(4)
                .numberFormat(SettingsManager.FORMAT_AUTOMATIC)
                .build();

        String json = config.toJson();
        JSONObject object = new JSONObject(json);
        assertEquals(1, object.getInt("version"));
        assertEquals("UNIT", object.getString("type"));

        ConversionConfig restored = ConversionConfig.fromJson(json);
        assertEquals(config, restored);
        assertEquals("12.5", restored.getValue());
        assertEquals(Arrays.asList("Kilometre", "Foot", "Inch"), restored.getTargets());
        assertEquals(4, restored.getPrecision());
    }

    @Test
    public void timeZoneConfigRoundTrips() throws Exception {
        ConversionConfig config = ConversionConfig.builder(ConversionConfig.TYPE_TIMEZONE)
                .sourceZone("Africa/Lagos")
                .destinationZone("Europe/London")
                .date("2026-11-17")
                .time("09:30")
                .note("world clock")
                .build();

        ConversionConfig restored = ConversionConfig.fromJson(config.toJson());
        assertEquals("Africa/Lagos", restored.getSourceZone());
        assertEquals("Europe/London", restored.getDestinationZone());
        assertEquals("2026-11-17", restored.getDate());
        assertEquals("09:30", restored.getTime());
        assertEquals("world clock", restored.getNote());
        assertNull(restored.getValue());
        assertTrue(restored.getTargets().isEmpty());
    }

    @Test
    public void calcAndCurrencyConfigsRoundTrip() throws Exception {
        ConversionConfig calc = ConversionConfig.builder(ConversionConfig.TYPE_CALC)
                .source("01:20:00")
                .targets(Collections.singletonList("+00:15:00"))
                .build();
        assertEquals(calc, ConversionConfig.fromJson(calc.toJson()));

        ConversionConfig currency = ConversionConfig.builder(ConversionConfig.TYPE_CURRENCY)
                .value("250")
                .source("USD")
                .targets(Arrays.asList("EUR", "GBP", "NGN"))
                .precision(2)
                .numberFormat(SettingsManager.FORMAT_FIXED)
                .build();
        assertEquals(currency, ConversionConfig.fromJson(currency.toJson()));
    }

    @Test
    public void optionalFieldsAreOmitted() throws Exception {
        String json = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("1")
                .source("Metre")
                .build().toJson();
        JSONObject object = new JSONObject(json);
        assertFalse(object.has("precision"));
        assertFalse(object.has("numberFormat"));
        assertFalse(object.has("date"));
        assertFalse(object.has("note"));
    }

    @Test
    public void invalidInputsAreRejected() throws Exception {
        assertRejected(null);
        assertRejected("   ");
        assertRejected("{not json");
        assertRejected("[]");
        assertRejected("{}");

        JSONObject wrongVersion = new JSONObject();
        wrongVersion.put("version", 2);
        wrongVersion.put("type", "UNIT");
        assertRejected(wrongVersion.toString());

        JSONObject unknownType = new JSONObject();
        unknownType.put("version", 1);
        unknownType.put("type", "WEATHER");
        assertRejected(unknownType.toString());

        JSONObject nonStringType = new JSONObject();
        nonStringType.put("version", 1);
        nonStringType.put("type", 7);
        assertRejected(nonStringType.toString());

        JSONObject nonNumericValue = new JSONObject();
        nonNumericValue.put("version", 1);
        nonNumericValue.put("type", "UNIT");
        nonNumericValue.put("value", "abc");
        assertRejected(nonNumericValue.toString());

        JSONObject badDate = new JSONObject();
        badDate.put("version", 1);
        badDate.put("type", "TIMEZONE");
        badDate.put("date", "17-11-2026");
        assertRejected(badDate.toString());

        JSONObject badTime = new JSONObject();
        badTime.put("version", 1);
        badTime.put("type", "TIMEZONE");
        badTime.put("time", "25:70");
        assertRejected(badTime.toString());

        JSONObject badZone = new JSONObject();
        badZone.put("version", 1);
        badZone.put("type", "TIMEZONE");
        badZone.put("sourceZone", "Mars/Olympus");
        assertRejected(badZone.toString());

        JSONObject badFormat = new JSONObject();
        badFormat.put("version", 1);
        badFormat.put("type", "UNIT");
        badFormat.put("numberFormat", "scientific");
        assertRejected(badFormat.toString());

        JSONObject controlChars = new JSONObject();
        controlChars.put("version", 1);
        controlChars.put("type", "UNIT");
        controlChars.put("source", "Metre\nInjected");
        assertRejected(controlChars.toString());
    }

    @Test
    public void targetLimitIsEnforced() throws Exception {
        ConversionConfig.Builder builder = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("1").source("Metre");
        for (int i = 0; i < 8; i++) {
            builder.addTarget("Target" + i);
        }
        ConversionConfig config = builder.build();
        assertEquals(8, config.getTargets().size());
        assertEquals(config, ConversionConfig.fromJson(config.toJson()));

        builder.addTarget("Target9");
        try {
            builder.build();
            fail("Expected ValidationException for 9 targets");
        } catch (ConversionConfig.ValidationException expected) {
            assertTrue(expected.getMessage().contains("Too many targets"));
        }
    }

    @Test
    public void precisionBoundsAreEnforced() {
        try {
            ConversionConfig.builder(ConversionConfig.TYPE_UNIT).value("1").precision(11).build();
            fail("Expected ValidationException");
        } catch (ConversionConfig.ValidationException expected) {
            assertTrue(expected.getMessage().contains("precision"));
        }
    }

    @Test
    public void allFiveConfigTypesRoundTrip() throws Exception {
        ConversionConfig unit = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("1").source("Metre").addTarget("Foot").build();
        ConversionConfig currency = ConversionConfig.builder(ConversionConfig.TYPE_CURRENCY)
                .value("10").source("USD").addTarget("EUR").build();
        ConversionConfig time = ConversionConfig.builder(ConversionConfig.TYPE_TIME)
                .value("2").source("Hours").addTarget("Minutes").build();
        ConversionConfig timeZone = ConversionConfig.builder(ConversionConfig.TYPE_TIMEZONE)
                .sourceZone("Europe/London").destinationZone("Asia/Tokyo")
                .date("2026-11-17").time("09:30").build();
        ConversionConfig calc = ConversionConfig.builder(ConversionConfig.TYPE_CALC)
                .source("01:20:00").addTarget("+00:15:00").build();

        ConversionConfig[] configs = {unit, currency, time, timeZone, calc};
        String[] types = {
                ConversionConfig.TYPE_UNIT, ConversionConfig.TYPE_CURRENCY,
                ConversionConfig.TYPE_TIME, ConversionConfig.TYPE_TIMEZONE,
                ConversionConfig.TYPE_CALC
        };
        for (int i = 0; i < configs.length; i++) {
            assertEquals(types[i], configs[i].getType());
            assertEquals(configs[i], ConversionConfig.fromJson(configs[i].toJson()));
        }
    }

    @Test
    public void arbitraryIanaAndFixedOffsetZonesAreAccepted() throws Exception {
        ConversionConfig config = ConversionConfig.builder(ConversionConfig.TYPE_TIMEZONE)
                .sourceZone("Pacific/Auckland")
                .destinationZone("UTC+05:45")
                .date("2026-11-17")
                .time("23:30")
                .build();
        ConversionConfig restored = ConversionConfig.fromJson(config.toJson());
        assertEquals("Pacific/Auckland", restored.getSourceZone());
        assertEquals("UTC+05:45", restored.getDestinationZone());
        assertEquals(config, restored);
    }

    @Test
    public void malformedFixedOffsetIsRejected() throws Exception {
        JSONObject badOffset = new JSONObject();
        badOffset.put("version", 1);
        badOffset.put("type", "TIMEZONE");
        badOffset.put("destinationZone", "UTC+99:99");
        assertRejected(badOffset.toString());
    }

    @Test
    public void fieldsAreTrimmed() throws Exception {
        ConversionConfig config = ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("  42  ")
                .source("  Metre  ")
                .addTarget("  Foot  ")
                .build();
        ConversionConfig restored = ConversionConfig.fromJson(config.toJson());
        assertEquals("42", restored.getValue());
        assertEquals("Metre", restored.getSource());
        assertEquals(Collections.singletonList("Foot"), restored.getTargets());
    }

    private void assertRejected(String json) {
        try {
            ConversionConfig.fromJson(json);
            fail("Expected ValidationException for: " + json);
        } catch (ConversionConfig.ValidationException expected) {
            assertTrue(expected.getMessage() != null);
        } catch (RuntimeException other) {
            fail("Unexpected runtime exception for: " + json + " -> " + other);
        }
    }
}
