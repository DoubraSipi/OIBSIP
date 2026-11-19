package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CityDataTest {

    private static final Set<String> REQUIRED_ZONES = new HashSet<>(Arrays.asList(
            "Africa/Lagos",
            "Europe/London",
            "America/New_York",
            "Asia/Tokyo",
            "Europe/Paris",
            "Asia/Dubai",
            "Australia/Sydney",
            "America/Los_Angeles"
    ));

    @Test
    public void catalogueHasFortyOneCities() {
        assertEquals(41, CityData.getCities().size());
    }

    @Test
    public void requiredCitiesArePresent() {
        Set<String> zones = new HashSet<>();
        for (City city : CityData.getCities()) {
            zones.add(city.zoneId);
        }
        for (String required : REQUIRED_ZONES) {
            assertTrue("Missing required zone " + required, zones.contains(required));
        }
    }

    @Test
    public void citiesAreSortedAlphabetically() {
        List<City> cities = CityData.getCities();
        for (int i = 1; i < cities.size(); i++) {
            assertTrue(cities.get(i - 1).name.compareToIgnoreCase(cities.get(i).name) <= 0);
        }
    }

    @Test
    public void cityMetadataFormatting() {
        City lagos = CityData.find("Africa/Lagos");
        assertNotNull(lagos);
        assertEquals("Lagos", lagos.name);
        assertEquals("Nigeria", lagos.country);
        assertEquals("Lagos, Nigeria", lagos.displayName());
        assertEquals("Lagos, Nigeria · Africa/Lagos", lagos.fullLabel());
        assertEquals("Lagos, Nigeria · Africa/Lagos", lagos.toString());
    }

    @Test
    public void findHandlesKnownAndUnknownZones() {
        assertEquals("Tokyo", CityData.find("Asia/Tokyo").name);
        assertNull(CityData.find("Europe/Nowhere"));
        assertNull(CityData.find(null));
    }

    @Test
    public void defaultsAreLagosAndLondon() {
        assertEquals("Africa/Lagos", CityData.getDefaultSource().zoneId);
        assertEquals("Europe/London", CityData.getDefaultDestination().zoneId);
    }

    @Test
    public void searchMatchesNameCountryAndZone() {
        assertEquals(1, CityData.search("London").size());
        assertEquals("London", CityData.search("London").get(0).name);

        List<City> nigeria = CityData.search("Nigeria");
        assertEquals(1, nigeria.size());
        assertEquals("Lagos", nigeria.get(0).name);

        List<City> usZones = CityData.search("America/");
        assertFalse(usZones.isEmpty());
        for (City city : usZones) {
            assertTrue(city.zoneId.startsWith("America/"));
        }

        assertTrue(CityData.search("zzzz").isEmpty());
        assertEquals(41, CityData.search(null).size());
        assertEquals(41, CityData.search("   ").size());
    }

    @Test
    public void searchIsCaseInsensitive() {
        assertEquals(1, CityData.search("lOnDoN").size());
        assertEquals(1, CityData.search("  tokyo  ").size());
    }
}
