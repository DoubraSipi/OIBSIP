package com.oibsip.calculator.history;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class HistoryJsonCodecTest {

    @Test
    public void roundTripPreservesEntriesInOrder() {
        List<HistoryEntry> entries = Arrays.asList(
                new HistoryEntry("id-1", "2+3", "5", 100L),
                new HistoryEntry("id-2", "5×4", "20", 200L));

        String json = HistoryJsonCodec.encode(entries);

        assertEquals(entries, HistoryJsonCodec.decode(json));
    }

    @Test
    public void preservesUnicodeAndSpecialCharacters() {
        HistoryEntry entry = new HistoryEntry(
                "id-1", "200+10%−(−3)", "1.5", 1_700_000_000_000L);

        List<HistoryEntry> decoded = HistoryJsonCodec.decode(
                HistoryJsonCodec.encode(Arrays.asList(entry)));

        assertEquals(1, decoded.size());
        assertEquals(entry, decoded.get(0));
    }

    @Test
    public void returnsEmptyListForMissingOrCorruptData() {
        assertTrue(HistoryJsonCodec.decode(null).isEmpty());
        assertTrue(HistoryJsonCodec.decode("").isEmpty());
        assertTrue(HistoryJsonCodec.decode("not json").isEmpty());
        assertTrue(HistoryJsonCodec.decode("{}").isEmpty());
    }

    @Test
    public void skipsMalformedEntriesWithoutDroppingValidOnes() throws Exception {
        JSONArray array = new JSONArray();
        array.put(new JSONObject().put("id", "missing-fields"));
        array.put(new JSONObject()
                .put("id", "valid")
                .put("expression", "1+1")
                .put("result", "2")
                .put("timestamp", 50L));
        array.put("not an object");

        List<HistoryEntry> decoded = HistoryJsonCodec.decode(array.toString());

        assertEquals(1, decoded.size());
        assertEquals("valid", decoded.get(0).getId());
        assertEquals("1+1", decoded.get(0).getExpression());
        assertEquals("2", decoded.get(0).getResult());
    }
}
