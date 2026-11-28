package com.oibsip.todoapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MigrationActivity extends Activity {

    public static final String EXTRA_UID = "extra_uid";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String uid;
    private String cancellingUid;
    private boolean signedOut;
    private SignOutCoordinator signOutCoordinator;
    private ProgressBar progressBar;
    private TextView statusText;
    private TextView summaryText;
    private Button retryButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_migration);

        uid = getIntent().getStringExtra(EXTRA_UID);
        progressBar = findViewById(R.id.progressMigration);
        statusText = findViewById(R.id.textMigrationStatus);
        summaryText = findViewById(R.id.textMigrationSummary);
        retryButton = findViewById(R.id.buttonRetryMigration);

        if (uid == null || uid.trim().isEmpty()) {
            goToDashboard();
            return;
        }

        retryButton.setOnClickListener(view -> startMigration());
        findViewById(R.id.buttonCancelMigration).setOnClickListener(view -> cancelMigrationAndSignOut());

        startMigration();
    }

    private void startMigration() {
        progressBar.setProgress(0);
        progressBar.setVisibility(View.VISIBLE);
        statusText.setText("");
        summaryText.setVisibility(View.GONE);
        retryButton.setVisibility(View.GONE);

        MigrationManager.migrate(this, uid, new MigrationManager.Callback() {
            @Override
            public void onProgress(int done, int total) {
                runOnUiThread(() -> {
                    progressBar.setMax(Math.max(1, total));
                    progressBar.setProgress(done);
                    statusText.setText(getString(R.string.migration_progress, done, total));
                });
            }

            @Override
            public void onSuccess(int count) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    statusText.setText("");
                    summaryText.setText(getString(R.string.migration_success, count));
                    summaryText.setVisibility(View.VISIBLE);
                    new Handler(Looper.getMainLooper()).postDelayed(
                            MigrationActivity.this::goToDashboard, 1800);
                });
            }

            @Override
            public void onFailure(String message) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    statusText.setText("");
                    summaryText.setText(message);
                    summaryText.setVisibility(View.VISIBLE);
                    retryButton.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void cancelMigrationAndSignOut() {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        String accountUid = current == null ? uid : current.getUid();
        if (accountUid == null || accountUid.trim().isEmpty()) {
            goToWelcome();
            return;
        }
        cancellingUid = accountUid;
        MigrationManager.cancel(accountUid);
        signOutCoordinator = new SignOutCoordinator(this, AppDatabase.get(this), accountUid,
                executor, new SignOutCoordinator.Callback() {
                    @Override
                    public void onSignedOut() {
                        signedOut = true;
                        goToWelcome();
                    }

                    @Override
                    public void onCancelled() {
                        MigrationManager.resume(accountUid);
                        cancellingUid = null;
                    }
                });
        signOutCoordinator.start();
    }

    @Override
    protected void onDestroy() {
        if (signOutCoordinator != null) {
            signOutCoordinator.cancel();
        }
        if (cancellingUid != null && !signedOut) {
            MigrationManager.resume(cancellingUid);
        }
        super.onDestroy();
    }

    private void goToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void goToWelcome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
