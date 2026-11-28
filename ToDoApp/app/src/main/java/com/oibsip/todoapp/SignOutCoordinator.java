package com.oibsip.todoapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.ProgressBar;

import androidx.lifecycle.Observer;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;
import java.util.concurrent.ExecutorService;

/**
 * Guards sign-out against silently removing unsynced local edits. Pending writes are counted for
 * the current UID only, then the user can sync, explicitly discard, or cancel.
 */
final class SignOutCoordinator {

    interface Callback {
        void onSignedOut();

        void onCancelled();
    }

    private final Activity activity;
    private final AppDatabase database;
    private final ExecutorService executor;
    private final String uid;
    private final Callback callback;

    private AlertDialog warningDialog;
    private AlertDialog discardDialog;
    private AlertDialog progressDialog;
    private Observer<List<WorkInfo>> workObserver;

    SignOutCoordinator(Activity activity, AppDatabase database, String uid,
                       ExecutorService executor, Callback callback) {
        this.activity = activity;
        this.database = database;
        this.uid = uid;
        this.executor = executor;
        this.callback = callback;
    }

    void start() {
        executor.execute(() -> {
            final int pending = SyncActions.pendingCount(database, uid);
            ui(() -> {
                if (unavailable()) {
                    return;
                }
                if (SignOutRules.hasPendingChanges(pending, 0)) {
                    showWarning(pending, 0, true);
                } else {
                    finishSignOut();
                }
            });
        });
    }

    /** Called by the hosting activity so observeForever never outlives the screen. */
    void cancel() {
        removeObserver();
        dismiss(warningDialog);
        dismiss(discardDialog);
        dismiss(progressDialog);
    }

    private void showWarning(final int pending, final int attempts, boolean canRetry) {
        dismiss(warningDialog);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(R.string.sign_out_pending_title)
                .setMessage(activity.getString(R.string.sign_out_pending_message, pending))
                .setNeutralButton(android.R.string.cancel, (dialog, which) -> {
                    warningDialog = null;
                    callback.onCancelled();
                });
        if (canRetry && SyncRetryRules.shouldRetry(true, true, attempts)) {
            builder.setPositiveButton(R.string.sign_out_sync_and_sign_out,
                    (dialog, which) -> {
                        warningDialog = null;
                        syncThenSignOut(attempts);
                    });
            builder.setNegativeButton(R.string.sign_out_discard,
                    (dialog, which) -> {
                        warningDialog = null;
                        showDiscardConfirmation();
                    });
        } else {
            builder.setPositiveButton(R.string.sign_out_discard,
                    (dialog, which) -> {
                        warningDialog = null;
                        showDiscardConfirmation();
                    });
        }
        warningDialog = builder.show();
    }

    private void showDiscardConfirmation() {
        dismiss(discardDialog);
        discardDialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.sign_out_discard_title)
                .setMessage(R.string.sign_out_discard_message)
                .setPositiveButton(R.string.sign_out_discard_confirm,
                        (dialog, which) -> {
                            discardDialog = null;
                            finishSignOut();
                        })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> {
                    discardDialog = null;
                    callback.onCancelled();
                })
                .show();
    }

    private void syncThenSignOut(int attempts) {
        dismiss(progressDialog);
        ProgressBar spinner = new ProgressBar(activity);
        spinner.setPadding(0, 24, 0, 24);
        progressDialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.sign_out_syncing_title)
                .setMessage(R.string.sign_out_syncing_message)
                .setView(spinner)
                .setCancelable(false)
                .show();

        WorkManager workManager = WorkManager.getInstance(activity.getApplicationContext());
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class).build();
        workManager.enqueueUniqueWork(TodoApplication.SYNC_NOW_WORK_NAME,
                ExistingWorkPolicy.REPLACE, request);
        observeWork(workManager, attempts);
    }

    private void observeWork(final WorkManager workManager, final int previousAttempts) {
        removeObserver();
        workObserver = infos -> {
            if (infos == null || infos.isEmpty()) {
                return;
            }
            boolean active = false;
            boolean succeeded = false;
            boolean failed = false;
            int attempts = previousAttempts;
            for (WorkInfo info : infos) {
                String state = info.getState().name();
                if (SyncRetryRules.isActiveState(state)) {
                    active = true;
                }
                if (SyncRetryRules.isSuccessState(state)) {
                    succeeded = true;
                }
                if (SyncRetryRules.isFailureState(state)) {
                    failed = true;
                }
                attempts = Math.max(attempts, info.getRunAttemptCount());
            }
            if (active) {
                return;
            }
            removeObserver();
            final boolean syncSucceeded = succeeded && !failed;
            final int finalAttempts = attempts;
            ui(() -> {
                if (unavailable()) {
                    return;
                }
                dismiss(progressDialog);
                checkAfterSync(syncSucceeded, finalAttempts);
            });
        };
        workManager.getWorkInfosForUniqueWorkLiveData(TodoApplication.SYNC_NOW_WORK_NAME)
                .observeForever(workObserver);
    }

    private void checkAfterSync(boolean syncSucceeded, int attempts) {
        executor.execute(() -> {
            final int pending = SyncActions.pendingCount(database, uid);
            ui(() -> {
                if (unavailable()) {
                    return;
                }
                if (!SignOutRules.hasPendingChanges(pending, 0)) {
                    finishSignOut();
                    return;
                }
                boolean canRetry = SignOutRules.shouldRetrySync(pending, 0, !syncSucceeded)
                        && SyncRetryRules.shouldRetry(true, true, attempts);
                showWarning(pending, attempts, canRetry);
            });
        });
    }

    private void finishSignOut() {
        removeObserver();
        executor.execute(() -> {
            FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
            if (current == null || !uid.equals(current.getUid())) {
                ui(callback::onCancelled);
                return;
            }
            WorkManager.getInstance(activity.getApplicationContext())
                    .cancelUniqueWork(TodoApplication.SYNC_NOW_WORK_NAME);
            ReminderScheduler.cancelAllForOwner(activity, uid);
            SyncActions.clearOwnerData(database, uid);
            FirebaseAuth.getInstance().signOut();
            ui(callback::onSignedOut);
        });
    }

    private void removeObserver() {
        if (workObserver == null) {
            return;
        }
        WorkManager.getInstance(activity.getApplicationContext())
                .getWorkInfosForUniqueWorkLiveData(TodoApplication.SYNC_NOW_WORK_NAME)
                .removeObserver(workObserver);
        workObserver = null;
    }

    private void dismiss(AlertDialog dialog) {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    private boolean unavailable() {
        return activity.isFinishing() || activity.isDestroyed();
    }

    private void ui(Runnable action) {
        activity.runOnUiThread(action);
    }
}
