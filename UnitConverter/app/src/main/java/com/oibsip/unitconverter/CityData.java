package com.oibsip.unitconverter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class CityData {

    private static final List<City> CITIES = Collections.unmodifiableList(Arrays.asList(
            new City("Lagos", "Nigeria", "Africa/Lagos"),
            new City("Accra", "Ghana", "Africa/Accra"),
            new City("Nairobi", "Kenya", "Africa/Nairobi"),
            new City("Johannesburg", "South Africa", "Africa/Johannesburg"),
            new City("Cairo", "Egypt", "Africa/Cairo"),
            new City("Casablanca", "Morocco", "Africa/Casablanca"),
            new City("Addis Ababa", "Ethiopia", "Africa/Addis_Ababa"),
            new City("London", "United Kingdom", "Europe/London"),
            new City("Paris", "France", "Europe/Paris"),
            new City("Berlin", "Germany", "Europe/Berlin"),
            new City("Madrid", "Spain", "Europe/Madrid"),
            new City("Rome", "Italy", "Europe/Rome"),
            new City("Amsterdam", "Netherlands", "Europe/Amsterdam"),
            new City("Istanbul", "Türkiye", "Europe/Istanbul"),
            new City("Moscow", "Russia", "Europe/Moscow"),
            new City("New York", "United States", "America/New_York"),
            new City("Chicago", "United States", "America/Chicago"),
            new City("Denver", "United States", "America/Denver"),
            new City("Los Angeles", "United States", "America/Los_Angeles"),
            new City("Toronto", "Canada", "America/Toronto"),
            new City("Vancouver", "Canada", "America/Vancouver"),
            new City("Mexico City", "Mexico", "America/Mexico_City"),
            new City("São Paulo", "Brazil", "America/Sao_Paulo"),
            new City("Buenos Aires", "Argentina", "America/Argentina/Buenos_Aires"),
            new City("Dubai", "United Arab Emirates", "Asia/Dubai"),
            new City("Riyadh", "Saudi Arabia", "Asia/Riyadh"),
            new City("Mumbai", "India", "Asia/Kolkata"),
            new City("Karachi", "Pakistan", "Asia/Karachi"),
            new City("Dhaka", "Bangladesh", "Asia/Dhaka"),
            new City("Bangkok", "Thailand", "Asia/Bangkok"),
            new City("Jakarta", "Indonesia", "Asia/Jakarta"),
            new City("Singapore", "Singapore", "Asia/Singapore"),
            new City("Hong Kong", "Hong Kong", "Asia/Hong_Kong"),
            new City("Beijing", "China", "Asia/Shanghai"),
            new City("Tokyo", "Japan", "Asia/Tokyo"),
            new City("Seoul", "South Korea", "Asia/Seoul"),
            new City("Sydney", "Australia", "Australia/Sydney"),
            new City("Perth", "Australia", "Australia/Perth"),
            new City("Auckland", "New Zealand", "Pacific/Auckland"),
            new City("Honolulu", "United States", "Pacific/Honolulu"),
            new City("Reykjavík", "Iceland", "Atlantic/Reykjavik")
    ));

    public static List<City> getCities() {
        List<City> sorted = new ArrayList<>(CITIES);
        Collections.sort(sorted, new Comparator<City>() {
            @Override
            public int compare(City a, City b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return sorted;
    }

    public static City find(String zoneId) {
        for (City city : CITIES) {
            if (city.zoneId.equals(zoneId)) return city;
        }
        return null;
    }

    public static City getDefaultSource() {
        City city = find("Africa/Lagos");
        return city != null ? city : CITIES.get(0);
    }

    public static City getDefaultDestination() {
        City city = find("Europe/London");
        return city != null ? city : CITIES.get(1);
    }

    public static List<City> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return getCities();
        }
        String q = query.trim().toLowerCase(Locale.US);
        List<City> matches = new ArrayList<>();
        for (City city : getCities()) {
            String haystack = (city.name + " " + city.country + " " + city.zoneId).toLowerCase(Locale.US);
            if (haystack.contains(q)) {
                matches.add(city);
            }
        }
        return matches;
    }
}
