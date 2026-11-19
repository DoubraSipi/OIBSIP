package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class HistoryManager {
    private static final String PREFS_NAME = "unit_converter_history";
    private static final String KEY_HISTORY = "history_items";
    private static final int MAX_ITEMS = 50;

    private final SharedPreferences prefs;

    public HistoryManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void addEntry(String entry) {
        List<String> history = getHistory();
        history.add(0, entry);
        while (history.size() > MAX_ITEMS) {
            history.remove(history.size() - 1);
        }
        saveHistory(history);
    }

    public List<String> getHistory() {
        String json = prefs.getString(KEY_HISTORY, "[]");
        List<String> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                list.add(array.optString(i));
            }
        } catch (JSONException e) {
            // ignore and return empty
        }
        return list;
    }

    public void clearHistory() {
        prefs.edit().putString(KEY_HISTORY, "[]").apply();
    }

    private void saveHistory(List<String> history) {
        JSONArray array = new JSONArray();
        for (String item : history) {
            array.put(item);
        }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply();
    }
}
