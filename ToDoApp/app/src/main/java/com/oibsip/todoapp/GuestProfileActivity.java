package com.oibsip.todoapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import java.util.concurrent.Executors;

public class GuestProfileActivity extends Activity {

    public static final String EXTRA_EDIT = "extra_edit";

    private EditText nameField;
    private EditText emailField;
    private TextView errorText;
    private boolean editing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guest_profile);

        nameField = findViewById(R.id.editGuestName);
        emailField = findViewById(R.id.editGuestEmail);
        errorText = findViewById(R.id.textError);
        editing = getIntent().getBooleanExtra(EXTRA_EDIT, false);

        if (editing) {
            Executors.newSingleThreadExecutor().execute(() -> {
                ProfileEntity profile = AppDatabase.get(this).profileDao().get(TaskEntity.OWNER_GUEST);
                if (profile != null) {
                    runOnUiThread(() -> {
                        nameField.setText(profile.fullName);
                        emailField.setText(profile.email);
                    });
                }
            });
        }

        findViewById(R.id.buttonSaveGuest).setOnClickListener(view -> save());
        findViewById(R.id.textBackLink).setOnClickListener(view -> finish());
    }

    private void save() {
        String name = nameField.getText().toString().trim();
        String email = emailField.getText().toString().trim();

        if (name.isEmpty()) {
            showError(getString(R.string.error_name_required));
            return;
        }
        if (!email.isEmpty() && !AuthUtils.isEmailValid(email)) {
            showError(getString(R.string.error_email_invalid));
            return;
        }

        final String finalName = name;
        final String finalEmail = email;
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            ProfileEntity profile = database.profileDao().get(TaskEntity.OWNER_GUEST);
            if (profile == null) {
                profile = new ProfileEntity();
                profile.id = TaskEntity.OWNER_GUEST;
                profile.ownerType = "guest";
                profile.createdAt = System.currentTimeMillis();
            }
            profile.fullName = finalName;
            profile.email = finalEmail;
            profile.updatedAt = System.currentTimeMillis();
            profile.synced = false;
            database.profileDao().insert(profile);

            runOnUiThread(() -> {
                Intent intent = new Intent(this, DashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        });
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}
