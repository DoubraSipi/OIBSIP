package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CityManager {
    private static final String PREFS_NAME = "unit_converter_cities";
    private static final String KEY_FAVOURITES = "favourite_city_zones";

    private final SharedPreferences prefs;

    public CityManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.contains(KEY_FAVOURITES)) {
            saveZones(new ArrayList<>(Arrays.asList(
                    "Africa/Lagos", "Europe/London", "America/New_York", "Asia/Tokyo")));
        }
    }

    public List<City> getFavourites() {
        List<City> result = new ArrayList<>();
        for (String zoneId : getZones()) {
            City city = CityData.find(zoneId);
            if (city != null) result.add(city);
        }
        return result;
    }

    /** Favourites may now be any IANA zone or fixed offset, not just a City. */
    public List<TimeZoneCatalog.ZoneOption> getFavouriteZones() {
        List<TimeZoneCatalog.ZoneOption> result = new ArrayList<>();
        for (String zoneId : getZones()) {
            try {
                result.add(TimeZoneCatalog.resolve(zoneId));
            } catch (DateTimeException e) {
                City city = CityData.find(zoneId);
                if (city != null) {
                    try {
                        result.add(TimeZoneCatalog.resolve(city.zoneId));
                    } catch (DateTimeException ignored) {
                        // Drop a corrupt stored entry.
                    }
                }
            }
        }
        return result;
    }

    public boolean isFavouriteZone(TimeZoneCatalog.ZoneOption option) {
        return getZones().contains(option.id);
    }

    public void addFavourite(TimeZoneCatalog.ZoneOption option) {
        addZone(option.id);
    }

    public void removeFavourite(TimeZoneCatalog.ZoneOption option) {
        removeZone(option.id);
    }

    public boolean isFavourite(City city) {
        return getZones().contains(city.zoneId);
    }

    public void addFavourite(City city) {
        addZone(city.zoneId);
    }

    public void removeFavourite(City city) {
        removeZone(city.zoneId);
    }

    private void addZone(String zoneId) {
        List<String> zones = getZones();
        if (!zones.contains(zoneId)) {
            zones.add(zoneId);
            saveZones(zones);
        }
    }

    private void removeZone(String zoneId) {
        List<String> zones = getZones();
        zones.remove(zoneId);
        saveZones(zones);
    }

    private List<String> getZones() {
        List<String> zones = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_FAVOURITES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                String zone = array.optString(i);
                if (!zone.isEmpty()) zones.add(zone);
            }
        } catch (JSONException ignored) {
        }
        return zones;
    }

    private void saveZones(List<String> zones) {
        JSONArray array = new JSONArray();
        for (String zone : zones) array.put(zone);
        prefs.edit().putString(KEY_FAVOURITES, array.toString()).apply();
    }
}
