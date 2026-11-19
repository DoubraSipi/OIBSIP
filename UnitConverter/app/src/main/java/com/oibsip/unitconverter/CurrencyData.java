package com.oibsip.unitconverter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class CurrencyData {

    private static final List<Currency> CURRENCIES =
            Collections.unmodifiableList(Arrays.asList(
                    new Currency("NGN", "Nigerian Naira"),
                    new Currency("USD", "US Dollar"),
                    new Currency("GBP", "British Pound"),
                    new Currency("EUR", "Euro"),
                    new Currency("CAD", "Canadian Dollar"),
                    new Currency("AUD", "Australian Dollar"),
                    new Currency("GHS", "Ghanaian Cedi"),
                    new Currency("ZAR", "South African Rand"),
                    new Currency("KES", "Kenyan Shilling"),
                    new Currency("INR", "Indian Rupee"),
                    new Currency("JPY", "Japanese Yen"),
                    new Currency("CNY", "Chinese Yuan"),
                    new Currency("AED", "UAE Dirham"),
                    new Currency("CHF", "Swiss Franc")
            ));

    public static List<Currency> getCurrencies() {
        return new ArrayList<>(CURRENCIES);
    }

    public static Currency find(String code) {
        for (Currency currency : CURRENCIES) {
            if (currency.code.equalsIgnoreCase(code)) return currency;
        }
        return null;
    }

    public static List<Currency> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getCurrencies();
        }
        String q = query.trim().toLowerCase(Locale.US);
        List<Currency> matches = new ArrayList<>();
        for (Currency currency : CURRENCIES) {
            String haystack = (currency.code + " " + currency.name).toLowerCase(Locale.US);
            if (haystack.contains(q)) matches.add(currency);
        }
        return matches;
    }
}
