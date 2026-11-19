package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CurrencyRepository {

    public static final String SOURCE_LIVE = "LIVE";
    public static final String SOURCE_CACHED = "CACHED";
    public static final String SOURCE_MANUAL = "MANUAL";

    private static final String PREFS_NAME = "unit_converter_currency";
    private static final String KEY_CACHE = "rate_cache";
    private static final String KEY_FAVOURITES = "favourite_currencies";
    private static final String MANUAL_PREFIX = "manual_";

    private final SharedPreferences prefs;
    private final CurrencyApiService apiService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private RateSnapshot liveSnapshot;

    public interface RateCallback {
        void onSuccess(RateSnapshot snapshot);
        void onError(String message, @Nullable RateSnapshot cachedSnapshot);
        void onFinished();
    }

    public static class RateSnapshot {
        public final String base;
        public final long timestampMillis;
        public final Map<String, Double> rates;
        public final String source;

        RateSnapshot(String base, long timestampMillis, Map<String, Double> rates, String source) {
            this.base = base;
            this.timestampMillis = timestampMillis;
            this.rates = rates;
            this.source = source;
        }
    }

    public static class RateQuote {
        public final double rate;
        public final String source;
        public final long timestampMillis;
        public final String baseCurrency;

        RateQuote(double rate, String source, long timestampMillis, String baseCurrency) {
            this.rate = rate;
            this.source = source;
            this.timestampMillis = timestampMillis;
            this.baseCurrency = baseCurrency;
        }
    }

    private static class ManualRate {
        final double rate;
        final long timestampMillis;

        ManualRate(double rate, long timestampMillis) {
            this.rate = rate;
            this.timestampMillis = timestampMillis;
        }
    }

    public CurrencyRepository(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        apiService = new CurrencyApiService();
        if (!prefs.contains(KEY_FAVOURITES)) {
            saveFavouriteCodes(new ArrayList<>(Arrays.asList("USD", "EUR", "GBP", "NGN")));
        }
    }

    @Nullable
    public RateSnapshot loadCachedSnapshot() {
        String json = prefs.getString(KEY_CACHE, null);
        if (json == null || json.isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            String base = root.optString("base", "");
            long timestamp = root.optLong("timestamp", 0L);
            JSONObject ratesObject = root.optJSONObject("rates");
            if (base.isEmpty() || ratesObject == null || ratesObject.length() == 0) return null;

            Map<String, Double> rates = new LinkedHashMap<>();
            Iterator<String> keys = ratesObject.keys();
            while (keys.hasNext()) {
                String code = keys.next();
                double value = ratesObject.optDouble(code, Double.NaN);
                if (!Double.isNaN(value) && value > 0) rates.put(code, value);
            }
            if (rates.isEmpty()) return null;
            return new RateSnapshot(base, timestamp, rates, SOURCE_CACHED);
        } catch (JSONException e) {
            return null;
        }
    }

    public void fetchLive(final String base, final RateCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    CurrencyApiService.RateResponse response = apiService.fetchRates(base);
                    final RateSnapshot snapshot = new RateSnapshot(
                            response.base, response.timestampMillis, response.rates, SOURCE_LIVE);
                    liveSnapshot = snapshot;
                    saveCache(snapshot);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(snapshot);
                            callback.onFinished();
                        }
                    });
                } catch (final Exception e) {
                    liveSnapshot = null;
                    final RateSnapshot cached = loadCachedSnapshot();
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError(describeError(e), cached);
                            callback.onFinished();
                        }
                    });
                }
            }
        });
    }

    private String describeError(Exception e) {
        if (e instanceof CurrencyApiService.ApiException) {
            return e.getMessage() != null ? e.getMessage() : "provider error";
        }
        if (e instanceof org.json.JSONException) {
            return "invalid response from the rate provider";
        }
        return "network error";
    }

    private void saveCache(RateSnapshot snapshot) {
        try {
            JSONObject root = new JSONObject();
            root.put("base", snapshot.base);
            root.put("timestamp", snapshot.timestampMillis);
            JSONObject rates = new JSONObject();
            for (Map.Entry<String, Double> entry : snapshot.rates.entrySet()) {
                rates.put(entry.getKey(), entry.getValue());
            }
            root.put("rates", rates);
            prefs.edit().putString(KEY_CACHE, root.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    @Nullable
    public RateQuote getQuote(String from, String to) {
        if (from == null || to == null) return null;

        ManualRate manual = readManualRate(from, to);
        if (manual != null) {
            return new RateQuote(manual.rate, SOURCE_MANUAL, manual.timestampMillis, from);
        }

        RateSnapshot snapshot = liveSnapshot != null ? liveSnapshot : loadCachedSnapshot();
        if (snapshot == null) return null;

        Double fromRate = snapshot.rates.get(from);
        Double toRate = snapshot.rates.get(to);
        if (fromRate == null || toRate == null || fromRate <= 0) return null;

        double quote = toRate / fromRate;
        if (!Double.isFinite(quote) || quote <= 0) return null;

        String source = liveSnapshot != null ? SOURCE_LIVE : SOURCE_CACHED;
        return new RateQuote(quote, source, snapshot.timestampMillis, snapshot.base);
    }

    public boolean hasManualRate(String from, String to) {
        return readManualRate(from, to) != null;
    }

    @Nullable
    public Double getManualRateValue(String from, String to) {
        ManualRate manual = readManualRate(from, to);
        return manual != null ? manual.rate : null;
    }

    public void saveManualRate(String from, String to, double rate) {
        long timestamp = System.currentTimeMillis();
        prefs.edit()
                .putString(manualKey(from, to), Double.toString(rate))
                .putLong(manualTimestampKey(from, to), timestamp)
                .apply();
    }

    public void clearManualRate(String from, String to) {
        prefs.edit()
                .remove(manualKey(from, to))
                .remove(manualTimestampKey(from, to))
                .remove(manualKey(to, from))
                .remove(manualTimestampKey(to, from))
                .apply();
    }

    @Nullable
    private ManualRate readManualRate(String from, String to) {
        String direct = prefs.getString(manualKey(from, to), null);
        if (direct != null) {
            try {
                double rate = Double.parseDouble(direct);
                if (Double.isFinite(rate) && rate > 0) {
                    return new ManualRate(rate, prefs.getLong(manualTimestampKey(from, to), 0L));
                }
            } catch (NumberFormatException ignored) {
            }
        }

        String inverse = prefs.getString(manualKey(to, from), null);
        if (inverse != null) {
            try {
                double rate = Double.parseDouble(inverse);
                if (Double.isFinite(rate) && rate > 0) {
                    return new ManualRate(1.0 / rate, prefs.getLong(manualTimestampKey(to, from), 0L));
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    private String manualKey(String from, String to) {
        return MANUAL_PREFIX + from + "_" + to;
    }

    private String manualTimestampKey(String from, String to) {
        return MANUAL_PREFIX + from + "_" + to + "_ts";
    }

    // ---------------- Favourites ----------------

    public List<String> getFavouriteCurrencyCodes() {
        List<String> codes = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_FAVOURITES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String code = array.optString(i);
                if (CurrencyData.find(code) != null && !codes.contains(code)) {
                    codes.add(code);
                }
            }
        } catch (JSONException ignored) {
        }
        return codes;
    }

    public boolean isFavouriteCurrency(String code) {
        return getFavouriteCurrencyCodes().contains(code);
    }

    public void addFavouriteCurrency(String code) {
        List<String> codes = getFavouriteCurrencyCodes();
        if (!codes.contains(code)) {
            codes.add(code);
            saveFavouriteCodes(codes);
        }
    }

    public void removeFavouriteCurrency(String code) {
        List<String> codes = getFavouriteCurrencyCodes();
        codes.remove(code);
        saveFavouriteCodes(codes);
    }

    private void saveFavouriteCodes(List<String> codes) {
        JSONArray array = new JSONArray();
        for (String code : codes) array.put(code);
        prefs.edit().putString(KEY_FAVOURITES, array.toString()).apply();
    }

    public void shutdown() {
        executor.shutdownNow();
    }
}
