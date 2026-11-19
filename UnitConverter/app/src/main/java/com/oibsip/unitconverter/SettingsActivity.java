package com.oibsip.unitconverter;

import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;

import com.google.android.material.button.MaterialButton;

import java.util.Arrays;
import java.util.List;

public class SettingsActivity extends BaseActivity {

    private SettingsManager settingsManager;
    private HistoryManager historyManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        settingsManager = new SettingsManager(this);
        historyManager = new HistoryManager(this);

        setupTheme();
        setupFont();
        setupPrecision();
        setupDefaultCategory();
        setupFormat();
        setupHaptics();
        setupDataManagement();
        setupAbout();
    }

    private void setupAbout() {
        TextView versionText = findViewById(R.id.versionText);
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            versionText.setText("Version " + info.versionName);
        } catch (Exception e) {
            versionText.setText(R.string.app_version);
        }
    }

    private void setupTheme() {
        RadioGroup group = findViewById(R.id.themeGroup);
        String mode = settingsManager.getThemeMode();
        if (SettingsManager.THEME_LIGHT.equals(mode)) group.check(R.id.themeLight);
        else if (SettingsManager.THEME_DARK.equals(mode)) group.check(R.id.themeDark);
        else group.check(R.id.themeSystem);

        group.setOnCheckedChangeListener((g, checkedId) -> {
            String newMode = SettingsManager.THEME_SYSTEM;
            if (checkedId == R.id.themeLight) newMode = SettingsManager.THEME_LIGHT;
            else if (checkedId == R.id.themeDark) newMode = SettingsManager.THEME_DARK;
            settingsManager.setThemeMode(newMode);
            SettingsManager.applyTheme(newMode);
            recreate();
        });
    }

    private void setupFont() {
        RadioGroup group = findViewById(R.id.fontGroup);
        String size = settingsManager.getFontSize();
        if (SettingsManager.FONT_SMALL.equals(size)) group.check(R.id.fontSmall);
        else if (SettingsManager.FONT_LARGE.equals(size)) group.check(R.id.fontLarge);
        else group.check(R.id.fontMedium);

        group.setOnCheckedChangeListener((g, checkedId) -> {
            String newSize = SettingsManager.FONT_MEDIUM;
            if (checkedId == R.id.fontSmall) newSize = SettingsManager.FONT_SMALL;
            else if (checkedId == R.id.fontLarge) newSize = SettingsManager.FONT_LARGE;
            settingsManager.setFontSize(newSize);
            recreate();
        });
    }

    private void setupPrecision() {
        Spinner spinner = findViewById(R.id.precisionSpinner);
        List<String> options = Arrays.asList("2", "4", "6", "8");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item, options);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinner.setAdapter(adapter);

        int current = settingsManager.getDecimalPrecision();
        int idx = options.indexOf(String.valueOf(current));
        if (idx >= 0) spinner.setSelection(idx);
        else spinner.setSelection(1);

        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                try {
                    int value = Integer.parseInt(options.get(position));
                    settingsManager.setDecimalPrecision(value);
                } catch (Exception ignored) {}
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }

    private void setupDefaultCategory() {
        Spinner spinner = findViewById(R.id.defaultCategorySpinner);
        List<String> categories = Converter.getCategories();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item, categories);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        spinner.setAdapter(adapter);

        String current = settingsManager.getDefaultCategory();
        int idx = categories.indexOf(current);
        if (idx >= 0) spinner.setSelection(idx);

        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                settingsManager.setDefaultCategory(categories.get(position));
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }

    private void setupFormat() {
        RadioGroup group = findViewById(R.id.formatGroup);
        String format = settingsManager.getNumberFormat();
        if (SettingsManager.FORMAT_FIXED.equals(format)) group.check(R.id.formatFixed);
        else group.check(R.id.formatAutomatic);

        group.setOnCheckedChangeListener((g, checkedId) -> {
            if (checkedId == R.id.formatFixed) settingsManager.setNumberFormat(SettingsManager.FORMAT_FIXED);
            else settingsManager.setNumberFormat(SettingsManager.FORMAT_AUTOMATIC);
        });
    }

    private void setupHaptics() {
        SwitchCompat hapticSwitch = findViewById(R.id.hapticSwitch);
        hapticSwitch.setChecked(settingsManager.isHapticEnabled());
        hapticSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> settingsManager.setHapticEnabled(isChecked));
    }

    private void setupDataManagement() {
        MaterialButton viewHistory = findViewById(R.id.viewHistoryButton);
        MaterialButton clearHistory = findViewById(R.id.clearHistoryButton);

        viewHistory.setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));
        clearHistory.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.clear_history)
                .setMessage(R.string.clear_history_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm, (dialog, which) -> historyManager.clearHistory())
                .show());
    }
}
