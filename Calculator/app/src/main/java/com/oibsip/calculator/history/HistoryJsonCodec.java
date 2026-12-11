package com.oibsip.calculator.history;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Serializes history entries to and from JSON for local persistence.
 */
public final class HistoryJsonCodec {

    private static final String KEY_ID = "id";
    private static final String KEY_EXPRESSION = "expression";
    private static final String KEY_RESULT = "result";
    private static final String KEY_TIMESTAMP = "timestamp";

    private HistoryJsonCodec() {
    }

    public static String encode(List<HistoryEntry> entries) {
        JSONArray array = new JSONArray();
        if (entries != null) {
            for (HistoryEntry entry : entries) {
                if (entry == null) {
                    continue;
                }
                JSONObject object = new JSONObject();
                try {
                    object.put(KEY_ID, entry.getId());
                    object.put(KEY_EXPRESSION, entry.getExpression());
                    object.put(KEY_RESULT, entry.getResult());
                    object.put(KEY_TIMESTAMP, entry.getTimestamp());
                    array.put(object);
                } catch (JSONException ignored) {
                    // Values are plain strings/longs; this should not happen.
                }
            }
        }
        return array.toString();
    }

    public static List<HistoryEntry> decode(String json) {
        List<HistoryEntry> entries = new ArrayList<>();
        if (json == null || json.isEmpty()) {
            return entries;
        }

        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }

                String id = object.optString(KEY_ID, "");
                String expression = object.optString(KEY_EXPRESSION, "");
                String result = object.optString(KEY_RESULT, "");
                if (id.isEmpty() || expression.isEmpty() || result.isEmpty()) {
                    continue;
                }

                long timestamp = object.optLong(KEY_TIMESTAMP, 0L);
                entries.add(new HistoryEntry(id, expression, result, timestamp));
            }
        } catch (JSONException ignored) {
            // Corrupt history should not crash the application; start with an empty list.
        }
        return entries;
    }
}
