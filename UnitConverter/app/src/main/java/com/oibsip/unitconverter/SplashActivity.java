package com.oibsip.unitconverter;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Lightweight branded launch screen. The real work starts in the Convert hub.
 */
public class SplashActivity extends Activity {

    private static final long SPLASH_DELAY_MS = 450L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable launchMain = new Runnable() {
        @Override
        public void run() {
            startActivity(new Intent(SplashActivity.this, MultiConvertActivity.class));
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        handler.postDelayed(launchMain, SPLASH_DELAY_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(launchMain);
        super.onDestroy();
    }
}
