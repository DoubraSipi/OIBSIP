package com.oibsip.unitconverter;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Isolated network layer for exchange rates.
 *
 * Provider: https://www.exchangerate-api.com/ (open access endpoint).
 * No API key is required. If the provider changes, only this class needs updating.
 */
public class CurrencyApiService {

    public static final String ENDPOINT = "https://open.er-api.com/v6/latest/";

    public static class RateResponse {
        public final String base;
        public final long timestampMillis;
        public final Map<String, Double> rates;

        RateResponse(String base, long timestampMillis, Map<String, Double> rates) {
            this.base = base;
            this.timestampMillis = timestampMillis;
            this.rates = rates;
        }
    }

    public static class ApiException extends Exception {
        public ApiException(String message) {
            super(message);
        }
    }

    public RateResponse fetchRates(String base) throws IOException, JSONException, ApiException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(ENDPOINT + base);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "UnitConverter/2.0");

            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new ApiException("HTTP " + status);
            }

            String body = readStream(connection.getInputStream());
            JSONObject root = new JSONObject(body);

            String result = root.optString("result", "");
            if (!"success".equalsIgnoreCase(result)) {
                throw new ApiException("provider reported failure");
            }

            String responseBase = root.optString("base_code", "");
            if (!base.equalsIgnoreCase(responseBase)) {
                throw new ApiException("unexpected base currency");
            }

            JSONObject ratesObject = root.optJSONObject("rates");
            if (ratesObject == null || ratesObject.length() == 0) {
                throw new ApiException("missing rates");
            }

            Map<String, Double> rates = new LinkedHashMap<>();
            Iterator<String> keys = ratesObject.keys();
            while (keys.hasNext()) {
                String code = keys.next();
                double value = ratesObject.optDouble(code, Double.NaN);
                if (!Double.isNaN(value) && value > 0) {
                    rates.put(code, value);
                }
            }
            if (rates.isEmpty()) {
                throw new ApiException("no valid rates");
            }

            long timestamp = root.optLong("time_last_update_unix", 0L) * 1000L;
            if (timestamp <= 0) timestamp = System.currentTimeMillis();

            return new RateResponse(responseBase.toUpperCase(), timestamp, rates);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) throw new IOException("empty response");
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }
}
