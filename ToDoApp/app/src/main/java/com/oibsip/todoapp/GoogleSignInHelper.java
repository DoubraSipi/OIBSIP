package com.oibsip.todoapp;

import android.app.Activity;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.concurrent.Executors;

public final class GoogleSignInHelper {

    public interface Callback {
        void onSuccess(FirebaseUser user);

        void onError(String message);
    }

    private GoogleSignInHelper() {
    }

    public static void signIn(Activity activity, Callback callback) {
        String serverClientId = activity.getString(R.string.google_web_client_id);
        if (serverClientId.trim().isEmpty()) {
            callback.onError(activity.getString(R.string.error_google_not_configured));
            return;
        }

        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();

        CredentialManager manager = CredentialManager.create(activity);
        manager.getCredentialAsync(
                activity,
                request,
                new android.os.CancellationSignal(),
                Executors.newSingleThreadExecutor(),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredential(activity, result.getCredential(), callback);
                    }

                    @Override
                    public void onError(GetCredentialException error) {
                        callback.onError(messageFor(activity, error));
                    }
                });
    }

    private static void handleCredential(Activity activity, Credential credential, Callback callback) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            callback.onError(activity.getString(R.string.error_google_failed));
            return;
        }

        try {
            String idToken = GoogleIdTokenCredential.createFrom(((CustomCredential) credential).getData()).getIdToken();
            AuthCredential authCredential = GoogleAuthProvider.getCredential(idToken, null);
            FirebaseAuth.getInstance().signInWithCredential(authCredential)
                    .addOnSuccessListener(result -> callback.onSuccess(result.getUser()))
                    .addOnFailureListener(error -> callback.onError(AuthUtils.friendlyError(activity, error)));
        } catch (Exception error) {
            callback.onError(activity.getString(R.string.error_google_token));
        }
    }

    private static String messageFor(Activity activity, GetCredentialException error) {
        if (error instanceof GetCredentialCancellationException) {
            return activity.getString(R.string.error_google_cancelled);
        }
        if (error instanceof NoCredentialException) {
            return activity.getString(R.string.error_google_no_account);
        }
        String message = error.getMessage();
        if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains("network")) {
            return activity.getString(R.string.error_network);
        }
        return activity.getString(R.string.error_google_failed);
    }
}
