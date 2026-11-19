package com.oibsip.unitconverter;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public abstract class BaseActivity extends AppCompatActivity {

    private String appliedFontSize;

    @Override
    protected void attachBaseContext(Context newBase) {
        SettingsManager settingsManager = new SettingsManager(newBase);
        float scale = SettingsManager.getFontScale(settingsManager.getFontSize());
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        config.fontScale = scale;
        Context context = newBase.createConfigurationContext(config);
        super.attachBaseContext(context);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SettingsManager settingsManager = new SettingsManager(this);
        appliedFontSize = settingsManager.getFontSize();
        SettingsManager.applyTheme(settingsManager.getThemeMode());
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        SettingsManager settingsManager = new SettingsManager(this);
        String current = settingsManager.getFontSize();
        if (appliedFontSize != null && !appliedFontSize.equals(current)) {
            appliedFontSize = current;
            recreate();
        }
    }
}
