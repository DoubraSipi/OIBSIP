package com.oibsip.todoapp;

import android.content.Context;
import android.util.Patterns;

import com.google.firebase.auth.FirebaseAuthException;

import java.util.Locale;

final class AuthUtils {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private AuthUtils() {
    }

    static boolean isEmailValid(String email) {
        return email != null && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    static boolean isPasswordValid(String password) {
        return password != null && password.length() >= MIN_PASSWORD_LENGTH;
    }

    static String friendlyError(Context context, Exception error) {
        if (error instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) error).getErrorCode();
            if (code != null) {
                String normalized = code.replaceFirst("^ERROR_", "")
                        .replace('_', '-')
                        .toLowerCase(Locale.ROOT);
                switch (normalized) {
                    case "invalid-email":
                        return context.getString(R.string.error_email_invalid);
                    case "email-already-in-use":
                        return context.getString(R.string.error_email_in_use);
                    case "weak-password":
                        return context.getString(R.string.error_weak_password);
                    case "wrong-password":
                    case "invalid-credential":
                        return context.getString(R.string.error_invalid_credentials);
                    case "user-not-found":
                        return context.getString(R.string.error_user_not_found);
                    case "user-disabled":
                        return context.getString(R.string.error_disabled);
                    case "too-many-requests":
                        return context.getString(R.string.error_too_many_requests);
                    case "network-error":
                    case "network-request-failed":
                        return context.getString(R.string.error_network);
                    default:
                        break;
                }
            }
        }
        return context.getString(R.string.error_generic);
    }
}
