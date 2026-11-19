package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class SettingsManager {
    private static final String PREFS_NAME = "unit_converter_prefs";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_PRECISION = "decimal_precision";
    private static final String KEY_DEFAULT_CATEGORY = "default_category";
    private static final String KEY_NUMBER_FORMAT = "number_format";
    private static final String KEY_HAPTIC = "haptic_feedback";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    public static final String FONT_SMALL = "small";
    public static final String FONT_MEDIUM = "medium";
    public static final String FONT_LARGE = "large";

    public static final String FORMAT_AUTOMATIC = "automatic";
    public static final String FORMAT_FIXED = "fixed";

    private final SharedPreferences prefs;

    public SettingsManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getThemeMode() {
        return prefs.getString(KEY_THEME, THEME_SYSTEM);
    }

    public void setThemeMode(String mode) {
        prefs.edit().putString(KEY_THEME, mode).apply();
    }

    public String getFontSize() {
        return prefs.getString(KEY_FONT_SIZE, FONT_MEDIUM);
    }

    public void setFontSize(String size) {
        prefs.edit().putString(KEY_FONT_SIZE, size).apply();
    }

    public int getDecimalPrecision() {
        return prefs.getInt(KEY_PRECISION, 4);
    }

    public void setDecimalPrecision(int precision) {
        prefs.edit().putInt(KEY_PRECISION, precision).apply();
    }

    public String getDefaultCategory() {
        return prefs.getString(KEY_DEFAULT_CATEGORY, Converter.LENGTH);
    }

    public void setDefaultCategory(String category) {
        prefs.edit().putString(KEY_DEFAULT_CATEGORY, category).apply();
    }

    public String getNumberFormat() {
        return prefs.getString(KEY_NUMBER_FORMAT, FORMAT_AUTOMATIC);
    }

    public void setNumberFormat(String format) {
        prefs.edit().putString(KEY_NUMBER_FORMAT, format).apply();
    }

    public boolean isHapticEnabled() {
        return prefs.getBoolean(KEY_HAPTIC, true);
    }

    public void setHapticEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HAPTIC, enabled).apply();
    }

    public static void applyTheme(String mode) {
        switch (mode) {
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

    public static float getFontScale(String size) {
        switch (size) {
            case FONT_SMALL:
                return 0.85f;
            case FONT_LARGE:
                return 1.15f;
            case FONT_MEDIUM:
            default:
                return 1.0f;
        }
    }
}
