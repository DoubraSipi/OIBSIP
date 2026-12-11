package com.oibsip.calculator;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.oibsip.calculator.utils.PreferencesManager;

/**
 * Applies the persisted theme before any activity content is created.
 */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        PreferencesManager.applyTheme(new PreferencesManager(this).getThemeMode());
        super.onCreate(savedInstanceState);
    }

    /**
     * Adds system-bar insets to the existing padding of a root view.
     */
    protected void applySystemInsets(int rootViewId) {
        View root = findViewById(rootViewId);
        final int paddingLeft = root.getPaddingLeft();
        final int paddingTop = root.getPaddingTop();
        final int paddingRight = root.getPaddingRight();
        final int paddingBottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    paddingLeft + insets.left,
                    paddingTop + insets.top,
                    paddingRight + insets.right,
                    paddingBottom + insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
