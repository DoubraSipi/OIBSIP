package com.oibsip.calculator.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.Objects;

/**
 * Stores user preferences that apply across the application.
 */
public class PreferencesManager {

    private static final String PREFS_NAME = "calculator_preferences";
    static final String KEY_THEME = "theme_mode";
    static final String KEY_ANGLE_MODE = "angle_mode";
    static final String KEY_PORTRAIT_SCIENTIFIC_MODE = "portrait_scientific_mode";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    public static final String ANGLE_DEG = "deg";
    public static final String ANGLE_RAD = "rad";

    public static final String MODE_BASIC = "basic";
    public static final String MODE_SCIENTIFIC = "scientific";

    private final PreferenceStore store;

    public PreferencesManager(Context context) {
        this(new SharedPreferencesStore(
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)));
    }

    PreferencesManager(PreferenceStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    public String getThemeMode() {
        return normalizeThemeMode(store.getString(KEY_THEME, THEME_SYSTEM));
    }

    public void setThemeMode(String mode) {
        store.putString(KEY_THEME, normalizeThemeMode(mode));
    }

    public static String normalizeThemeMode(String mode) {
        if (THEME_LIGHT.equals(mode) || THEME_DARK.equals(mode)) {
            return mode;
        }
        return THEME_SYSTEM;
    }

    public String getAngleMode() {
        return normalizeAngleMode(store.getString(KEY_ANGLE_MODE, ANGLE_DEG));
    }

    public void setAngleMode(String mode) {
        store.putString(KEY_ANGLE_MODE, normalizeAngleMode(mode));
    }

    public static String normalizeAngleMode(String mode) {
        return ANGLE_RAD.equals(mode) ? ANGLE_RAD : ANGLE_DEG;
    }

    public String getPortraitScientificMode() {
        return normalizeScientificMode(
                store.getString(KEY_PORTRAIT_SCIENTIFIC_MODE, MODE_BASIC));
    }

    public void setPortraitScientificMode(String mode) {
        store.putString(KEY_PORTRAIT_SCIENTIFIC_MODE, normalizeScientificMode(mode));
    }

    public static String normalizeScientificMode(String mode) {
        return MODE_SCIENTIFIC.equals(mode) ? MODE_SCIENTIFIC : MODE_BASIC;
    }

    public static void applyTheme(String mode) {
        switch (normalizeThemeMode(mode)) {
            case THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case THEME_SYSTEM:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
        }
    }

    /**
     * Minimal storage contract so preference behavior can be verified without a device.
     */
    interface PreferenceStore {
        String getString(String key, String defaultValue);

        void putString(String key, String value);
    }

    private static final class SharedPreferencesStore implements PreferenceStore {

        private final SharedPreferences preferences;

        private SharedPreferencesStore(SharedPreferences preferences) {
            this.preferences = preferences;
        }

        @Override
        public String getString(String key, String defaultValue) {
            return preferences.getString(key, defaultValue);
        }

        @Override
        public void putString(String key, String value) {
            preferences.edit().putString(key, value).apply();
        }
    }
}
