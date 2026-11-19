package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Persists preferred Multi-Convert targets.
 *
 * <p>Kept separate from QuickSpace and history storage. Stored entries are
 * validated against the current unit/currency catalogues on every read so a
 * corrupt or outdated preference can never inject an unsupported target.</p>
 */
public class MultiTargetStore {

    public static final int MAX_TARGETS = 8;

    private static final String PREFS_NAME = "unit_converter_multi";
    private static final String KEY_UNIT = "targets_unit_";
    private static final String KEY_CURRENCY = "targets_currency_";

    private final SharedPreferences prefs;

    public MultiTargetStore(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public List<String> getUnitTargets(String category) {
        return load(KEY_UNIT + safeKey(category), allowedUnits(category));
    }

    public void saveUnitTargets(String category, List<String> targets) {
        save(KEY_UNIT + safeKey(category), targets, allowedUnits(category));
    }

    public List<String> getCurrencyTargets(String sourceCode) {
        return load(KEY_CURRENCY + safeKey(sourceCode), allowedCurrencies());
    }

    public void saveCurrencyTargets(String sourceCode, List<String> targets) {
        save(KEY_CURRENCY + safeKey(sourceCode), targets, allowedCurrencies());
    }

    private static Set<String> allowedUnits(String category) {
        return new HashSet<>(Converter.getUnits(category));
    }

    private static Set<String> allowedCurrencies() {
        Set<String> codes = new HashSet<>();
        for (Currency currency : CurrencyData.getCurrencies()) {
            codes.add(currency.code);
        }
        return codes;
    }

    private List<String> load(String key, Set<String> allowed) {
        LinkedHashSet<String> result = new LinkedHashSet<>();
        String json = prefs.getString(key, "[]");
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length() && result.size() < MAX_TARGETS; i++) {
                String value = array.optString(i, null);
                if (value != null && allowed.contains(value)) {
                    result.add(value);
                }
            }
        } catch (JSONException | RuntimeException ignored) {
            // Treat a corrupt store as empty; the user can reselect targets.
        }
        return new ArrayList<>(result);
    }

    private void save(String key, List<String> targets, Set<String> allowed) {
        LinkedHashSet<String> clean = new LinkedHashSet<>();
        if (targets != null) {
            for (String target : targets) {
                if (target != null && allowed.contains(target) && clean.size() < MAX_TARGETS) {
                    clean.add(target);
                }
            }
        }
        JSONArray array = new JSONArray();
        for (String target : clean) {
            array.put(target);
        }
        prefs.edit().putString(key, array.toString()).apply();
    }

    private static String safeKey(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[^A-Za-z0-9_]", "_");
    }

    /** Helpers used by the UI to offer only valid, unselected targets. */
    public static List<String> availableUnitTargets(String category, String fromUnit,
            List<String> selected) {
        List<String> all = Converter.getUnits(category);
        List<String> out = new ArrayList<>();
        for (String unit : all) {
            if (!unit.equals(fromUnit) && (selected == null || !selected.contains(unit))) {
                out.add(unit);
            }
        }
        return out;
    }

    public static List<String> availableCurrencyTargets(String fromCode, List<String> selected) {
        List<String> out = new ArrayList<>();
        for (Currency currency : CurrencyData.getCurrencies()) {
            if (!currency.code.equals(fromCode)
                    && (selected == null || !selected.contains(currency.code))) {
                out.add(currency.code);
            }
        }
        return out;
    }

    /** Default targets used on first visit, if they are valid for the source. */
    public static List<String> defaultUnitTargets(String category, String fromUnit) {
        List<String> units = Converter.getUnits(category);
        List<String> out = new ArrayList<>();
        for (String unit : Arrays.asList("Kilometre", "Centimetre", "Mile", "Foot")) {
            if (!unit.equals(fromUnit) && units.contains(unit) && out.size() < 3) {
                out.add(unit);
            }
        }
        if (out.isEmpty()) {
            for (String unit : units) {
                if (!unit.equals(fromUnit)) out.add(unit);
                if (out.size() == 3) break;
            }
        }
        return out;
    }

    public static List<String> defaultCurrencyTargets(String fromCode) {
        List<String> out = new ArrayList<>();
        for (String code : Arrays.asList("USD", "EUR", "GBP", "NGN")) {
            if (!code.equals(fromCode) && CurrencyData.find(code) != null && out.size() < 3) {
                out.add(code);
            }
        }
        return out;
    }
}
