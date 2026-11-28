package com.oibsip.todoapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class RegisterActivity extends Activity {

    public static final String EXTRA_MIGRATE = "extra_migrate";

    private EditText nameField;
    private EditText emailField;
    private EditText passwordField;
    private EditText confirmPasswordField;
    private TextView errorText;
    private TextView successText;
    private ProgressBar progressBar;
    private Button registerButton;
    private Button googleButton;
    private boolean inProgress;
    private boolean migrate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        migrate = getIntent().getBooleanExtra(EXTRA_MIGRATE, false);

        nameField = findViewById(R.id.editFullName);
        emailField = findViewById(R.id.editEmail);
        passwordField = findViewById(R.id.editPassword);
        confirmPasswordField = findViewById(R.id.editConfirmPassword);
        errorText = findViewById(R.id.textError);
        successText = findViewById(R.id.textSuccess);
        progressBar = findViewById(R.id.progressBar);
        registerButton = findViewById(R.id.buttonRegister);
        googleButton = findViewById(R.id.buttonGoogleSignIn);

        PasswordVisibility.attach(passwordField, this);
        PasswordVisibility.attach(confirmPasswordField, this);

        registerButton.setOnClickListener(view -> register());
        googleButton.setOnClickListener(view -> googleSignIn());

        findViewById(R.id.textLoginLink).setOnClickListener(view -> {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra(LoginActivity.EXTRA_MIGRATE, migrate);
            startActivity(intent);
        });

        findViewById(R.id.textBackLink).setOnClickListener(view -> finish());
    }

    private void register() {
        if (inProgress) {
            return;
        }
        final String fullName = nameField.getText().toString().trim();
        final String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        String confirmPassword = confirmPasswordField.getText().toString();

        if (fullName.isEmpty()) {
            showError(getString(R.string.error_name_required));
            return;
        }
        if (fullName.length() < 2) {
            showError(getString(R.string.error_name_short));
            return;
        }
        if (!AuthUtils.isEmailValid(email)) {
            showError(email.isEmpty() ? getString(R.string.error_email_required) : getString(R.string.error_email_invalid));
            return;
        }
        if (password.isEmpty()) {
            showError(getString(R.string.error_password_required));
            return;
        }
        if (!AuthUtils.isPasswordValid(password)) {
            showError(getString(R.string.error_password_short));
            return;
        }
        if (!password.equals(confirmPassword)) {
            showError(getString(R.string.error_password_mismatch));
            return;
        }

        beginWork();
        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        fail(getString(R.string.error_account_missing));
                    } else {
                        saveProfile(user.getUid(), fullName, email);
                    }
                })
                .addOnFailureListener(error -> fail(AuthUtils.friendlyError(this, error)));
    }

    private void saveProfile(String uid, String fullName, String email) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("uid", uid);
        profile.put("fullName", fullName);
        profile.put("email", email);
        profile.put("createdAt", FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance().collection("users").document(uid).set(profile)
                .addOnSuccessListener(ignored -> onAccountReady(uid))
                .addOnFailureListener(error -> fail(getString(R.string.error_profile_save)));
    }

    private void googleSignIn() {
        if (inProgress) {
            return;
        }
        beginWork();
        GoogleSignInHelper.signIn(this, new GoogleSignInHelper.Callback() {
            @Override
            public void onSuccess(FirebaseUser user) {
                if (user == null) {
                    fail(getString(R.string.error_account_missing));
                } else {
                    ensureGoogleProfile(user);
                }
            }

            @Override
            public void onError(String message) {
                fail(message);
            }
        });
    }

    private void ensureGoogleProfile(FirebaseUser user) {
        final String uid = user.getUid();
        final FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        final com.google.firebase.firestore.DocumentReference ref = firestore.collection("users").document(uid);

        firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(ref);
            if (!snapshot.exists()) {
                Map<String, Object> profile = new HashMap<>();
                profile.put("uid", uid);
                profile.put("fullName", user.getDisplayName() == null ? "" : user.getDisplayName());
                profile.put("email", user.getEmail() == null ? "" : user.getEmail());
                profile.put("createdAt", FieldValue.serverTimestamp());
                transaction.set(ref, profile);
            }
            return null;
        }).addOnSuccessListener(ignored -> onAccountReady(uid))
                .addOnFailureListener(error -> fail(getString(R.string.error_profile_save)));
    }

    private void beginWork() {
        inProgress = true;
        errorText.setVisibility(View.GONE);
        successText.setVisibility(View.GONE);
        setLoading(true);
    }

    private void fail(String message) {
        inProgress = false;
        setLoading(false);
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void onAccountReady(String uid) {
        inProgress = false;
        setLoading(false);
        errorText.setVisibility(View.GONE);
        successText.setText(R.string.registration_success);
        successText.setVisibility(View.VISIBLE);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Intent intent;
            if (migrate) {
                intent = new Intent(this, MigrationActivity.class);
                intent.putExtra(MigrationActivity.EXTRA_UID, uid);
            } else {
                intent = new Intent(this, DashboardActivity.class);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        }, 1600);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        registerButton.setEnabled(!loading);
        googleButton.setEnabled(!loading);
        nameField.setEnabled(!loading);
        emailField.setEnabled(!loading);
        passwordField.setEnabled(!loading);
        confirmPasswordField.setEnabled(!loading);
    }

    private void showError(String message) {
        successText.setVisibility(View.GONE);
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}
