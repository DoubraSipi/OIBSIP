package com.oibsip.todoapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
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

public class LoginActivity extends Activity {

    public static final String EXTRA_MIGRATE = "extra_migrate";

    private EditText emailField;
    private EditText passwordField;
    private TextView errorText;
    private ProgressBar progressBar;
    private Button loginButton;
    private Button googleButton;
    private boolean inProgress;
    private boolean migrate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        migrate = getIntent().getBooleanExtra(EXTRA_MIGRATE, false);

        emailField = findViewById(R.id.editEmail);
        passwordField = findViewById(R.id.editPassword);
        errorText = findViewById(R.id.textError);
        progressBar = findViewById(R.id.progressBar);
        loginButton = findViewById(R.id.buttonLogin);
        googleButton = findViewById(R.id.buttonGoogleSignIn);

        PasswordVisibility.attach(passwordField, this);

        loginButton.setOnClickListener(view -> login());
        googleButton.setOnClickListener(view -> googleSignIn());

        findViewById(R.id.textForgotPasswordLink).setOnClickListener(view ->
                startActivity(new Intent(this, ForgotPasswordActivity.class)));

        findViewById(R.id.textRegisterLink).setOnClickListener(view -> {
            Intent intent = new Intent(this, RegisterActivity.class);
            intent.putExtra(RegisterActivity.EXTRA_MIGRATE, migrate);
            startActivity(intent);
        });

        findViewById(R.id.textBackLink).setOnClickListener(view -> finish());
    }

    private void login() {
        if (inProgress) {
            return;
        }
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();

        if (email.isEmpty()) {
            showError(getString(R.string.error_email_required));
            return;
        }
        if (!AuthUtils.isEmailValid(email)) {
            showError(getString(R.string.error_email_invalid));
            return;
        }
        if (password.isEmpty()) {
            showError(getString(R.string.error_password_required));
            return;
        }

        beginWork();
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        fail(getString(R.string.error_account_missing));
                    } else {
                        onSignedIn(user);
                    }
                })
                .addOnFailureListener(error -> fail(AuthUtils.friendlyError(this, error)));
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
                    ensureProfile(user);
                }
            }

            @Override
            public void onError(String message) {
                fail(message);
            }
        });
    }

    private void ensureProfile(FirebaseUser user) {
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
        }).addOnSuccessListener(ignored -> onSignedIn(user))
                .addOnFailureListener(error -> fail(getString(R.string.error_profile_save)));
    }

    private void onSignedIn(FirebaseUser user) {
        setLoading(false);
        inProgress = false;
        Intent intent;
        if (migrate) {
            intent = new Intent(this, MigrationActivity.class);
            intent.putExtra(MigrationActivity.EXTRA_UID, user.getUid());
        } else {
            intent = new Intent(this, DashboardActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void beginWork() {
        inProgress = true;
        errorText.setVisibility(View.GONE);
        setLoading(true);
    }

    private void fail(String message) {
        inProgress = false;
        setLoading(false);
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        googleButton.setEnabled(!loading);
        emailField.setEnabled(!loading);
        passwordField.setEnabled(!loading);
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}
