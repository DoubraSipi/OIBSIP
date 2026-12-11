package com.oibsip.calculator.settings;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.oibsip.calculator.BaseActivity;
import com.oibsip.calculator.R;
import com.oibsip.calculator.history.HistoryEntry;
import com.oibsip.calculator.history.HistoryRepository;
import com.oibsip.calculator.history.SharedPreferencesHistoryRepository;
import com.oibsip.calculator.utils.PreferencesManager;

import java.util.List;

/**
 * Lets the user choose the app theme and manage saved history.
 */
public class SettingsActivity extends BaseActivity {

    private PreferencesManager preferences;
    private HistoryRepository historyRepository;
    private RadioGroup themeGroup;
    private TextView historySummary;
    private View clearHistoryButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        applySystemInsets(R.id.settingsRoot);

        preferences = new PreferencesManager(this);
        historyRepository = new SharedPreferencesHistoryRepository(this);

        themeGroup = findViewById(R.id.themeGroup);
        historySummary = findViewById(R.id.historySummary);
        clearHistoryButton = findViewById(R.id.buttonClearSettingsHistory);

        findViewById(R.id.buttonSettingsBack).setOnClickListener(view -> finish());
        clearHistoryButton.setOnClickListener(view -> confirmClearHistory());

        bindThemeOptions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHistorySummary();
    }

    private void bindThemeOptions() {
        String currentMode = preferences.getThemeMode();
        themeGroup.check(themeViewId(currentMode));
        themeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String selectedMode = themeMode(checkedId);
            if (selectedMode == null || selectedMode.equals(preferences.getThemeMode())) {
                return;
            }
            preferences.setThemeMode(selectedMode);
            PreferencesManager.applyTheme(selectedMode);
        });
    }

    private void refreshHistorySummary() {
        List<HistoryEntry> entries = historyRepository.getAll();
        int count = entries.size();

        if (count == 0) {
            historySummary.setText(R.string.settings_history_empty);
        } else {
            historySummary.setText(getResources().getQuantityString(
                    R.plurals.settings_history_count, count, count));
        }

        boolean hasHistory = count > 0;
        clearHistoryButton.setEnabled(hasHistory);
        clearHistoryButton.setAlpha(hasHistory ? 1f : 0.4f);
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_history)
                .setMessage(R.string.clear_history_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.clear, (dialog, which) -> {
                    historyRepository.clear();
                    refreshHistorySummary();
                    Toast.makeText(this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private static int themeViewId(String mode) {
        switch (PreferencesManager.normalizeThemeMode(mode)) {
            case PreferencesManager.THEME_LIGHT:
                return R.id.themeLight;
            case PreferencesManager.THEME_DARK:
                return R.id.themeDark;
            case PreferencesManager.THEME_SYSTEM:
            default:
                return R.id.themeSystem;
        }
    }

    private static String themeMode(int checkedId) {
        if (checkedId == R.id.themeLight) {
            return PreferencesManager.THEME_LIGHT;
        }
        if (checkedId == R.id.themeDark) {
            return PreferencesManager.THEME_DARK;
        }
        if (checkedId == R.id.themeSystem) {
            return PreferencesManager.THEME_SYSTEM;
        }
        return null;
    }
}
