package com.oibsip.calculator.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

public class PreferencesManagerTest {

    private final InMemoryPreferenceStore store = new InMemoryPreferenceStore();

    @Test
    public void normalizesSupportedThemeModes() {
        assertEquals(PreferencesManager.THEME_SYSTEM,
                PreferencesManager.normalizeThemeMode(PreferencesManager.THEME_SYSTEM));
        assertEquals(PreferencesManager.THEME_LIGHT,
                PreferencesManager.normalizeThemeMode(PreferencesManager.THEME_LIGHT));
        assertEquals(PreferencesManager.THEME_DARK,
                PreferencesManager.normalizeThemeMode(PreferencesManager.THEME_DARK));
    }

    @Test
    public void fallsBackToSystemForUnknownOrMissingValues() {
        assertEquals(PreferencesManager.THEME_SYSTEM,
                PreferencesManager.normalizeThemeMode("unsupported"));
        assertEquals(PreferencesManager.THEME_SYSTEM,
                PreferencesManager.normalizeThemeMode(null));
    }

    @Test
    public void defaultsToSystemWhenNothingHasBeenSaved() {
        PreferencesManager preferences = new PreferencesManager(store);

        assertEquals(PreferencesManager.THEME_SYSTEM, preferences.getThemeMode());
    }

    @Test
    public void persistsSelectedThemeMode() {
        PreferencesManager preferences = new PreferencesManager(store);

        preferences.setThemeMode(PreferencesManager.THEME_DARK);
        assertEquals(PreferencesManager.THEME_DARK, preferences.getThemeMode());

        preferences.setThemeMode(PreferencesManager.THEME_LIGHT);
        assertEquals(PreferencesManager.THEME_LIGHT, preferences.getThemeMode());
    }

    @Test
    public void normalizesValueBeforePersisting() {
        PreferencesManager preferences = new PreferencesManager(store);

        preferences.setThemeMode("unsupported");

        assertEquals(PreferencesManager.THEME_SYSTEM, preferences.getThemeMode());
        assertEquals(PreferencesManager.THEME_SYSTEM,
                store.values.get(PreferencesManager.KEY_THEME));
    }

    @Test
    public void retainsThemeAcrossManagerInstances() {
        new PreferencesManager(store).setThemeMode(PreferencesManager.THEME_DARK);

        PreferencesManager reopened = new PreferencesManager(store);

        assertEquals(PreferencesManager.THEME_DARK, reopened.getThemeMode());
    }

    @Test
    public void normalizesUnexpectedStoredValueOnRead() {
        store.values.put(PreferencesManager.KEY_THEME, "garbage");

        assertEquals(PreferencesManager.THEME_SYSTEM, new PreferencesManager(store).getThemeMode());
    }

    @Test
    public void angleModeDefaultsToDegreesAndNormalizesUnknownValues() {
        PreferencesManager preferences = new PreferencesManager(store);

        assertEquals(PreferencesManager.ANGLE_DEG, preferences.getAngleMode());
        assertEquals(PreferencesManager.ANGLE_DEG,
                PreferencesManager.normalizeAngleMode("garbage"));
        assertEquals(PreferencesManager.ANGLE_RAD,
                PreferencesManager.normalizeAngleMode(PreferencesManager.ANGLE_RAD));
    }

    @Test
    public void persistsAngleModeAcrossInstances() {
        new PreferencesManager(store).setAngleMode(PreferencesManager.ANGLE_RAD);

        assertEquals(PreferencesManager.ANGLE_RAD, new PreferencesManager(store).getAngleMode());
    }

    @Test
    public void portraitScientificModeDefaultsToBasicAndPersists() {
        PreferencesManager preferences = new PreferencesManager(store);
        assertEquals(PreferencesManager.MODE_BASIC, preferences.getPortraitScientificMode());

        preferences.setPortraitScientificMode(PreferencesManager.MODE_SCIENTIFIC);
        assertEquals(PreferencesManager.MODE_SCIENTIFIC, preferences.getPortraitScientificMode());
        assertEquals(PreferencesManager.MODE_SCIENTIFIC,
                store.values.get(PreferencesManager.KEY_PORTRAIT_SCIENTIFIC_MODE));

        preferences.setPortraitScientificMode("unsupported");
        assertEquals(PreferencesManager.MODE_BASIC, preferences.getPortraitScientificMode());
    }

    private static final class InMemoryPreferenceStore
            implements PreferencesManager.PreferenceStore {

        private final Map<String, String> values = new HashMap<>();

        @Override
        public String getString(String key, String defaultValue) {
            return values.containsKey(key) ? values.get(key) : defaultValue;
        }

        @Override
        public void putString(String key, String value) {
            values.put(key, value);
        }
    }
}
