package com.oibsip.todoapp;

import android.app.Activity;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Base activity for in-app pages. Adds one small, low-contrast ETO mark in the
 * top-right corner so the brand stays present without competing with content.
 */
public abstract class EtoActivity extends Activity {

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        addBrandMark();
    }

    @Override
    public void setContentView(android.view.View view) {
        super.setContentView(view);
        addBrandMark();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    private void addBrandMark() {
        FrameLayout content = findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.eto_logo_mark);
        mark.setAlpha(0.32f);
        mark.setAdjustViewBounds(true);
        mark.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mark.setClickable(false);
        mark.setFocusable(false);
        mark.setContentDescription(getString(R.string.content_description_logo));

        int width = dp(30);
        int height = dp(28);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height,
                Gravity.TOP | Gravity.END);
        int margin = dp(10);
        params.setMargins(margin, margin, margin, margin);
        mark.setLayoutParams(params);
        content.addView(mark);
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics()));
    }
}
