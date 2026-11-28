package com.oibsip.todoapp;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends Activity {

    private EditText emailField;
    private TextView errorText;
    private TextView messageText;
    private ProgressBar progressBar;
    private Button resetButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        emailField = findViewById(R.id.editEmail);
        errorText = findViewById(R.id.textError);
        messageText = findViewById(R.id.textMessage);
        progressBar = findViewById(R.id.progressBar);
        resetButton = findViewById(R.id.buttonResetPassword);

        resetButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                sendResetLink();
            }
        });

        findViewById(R.id.textBackLink).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
    }

    private void sendResetLink() {
        String email = emailField.getText().toString().trim();

        if (email.isEmpty()) {
            showError(getString(R.string.error_email_required));
            return;
        }
        if (!AuthUtils.isEmailValid(email)) {
            showError(getString(R.string.error_email_invalid));
            return;
        }

        setLoading(true);
        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                .addOnSuccessListener(ignored -> {
                    setLoading(false);
                    messageText.setText(R.string.reset_email_sent);
                    messageText.setVisibility(View.VISIBLE);
                })
                .addOnFailureListener(error -> {
                    setLoading(false);
                    showError(AuthUtils.friendlyError(this, error));
                });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        resetButton.setEnabled(!loading);
        emailField.setEnabled(!loading);
        if (loading) {
            errorText.setVisibility(View.GONE);
            messageText.setVisibility(View.GONE);
        }
    }

    private void showError(String message) {
        messageText.setVisibility(View.GONE);
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }
}
