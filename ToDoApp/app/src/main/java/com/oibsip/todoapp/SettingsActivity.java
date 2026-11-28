package com.oibsip.todoapp;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Switch;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SettingsActivity extends EtoActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SignOutCoordinator signOutCoordinator;
    private FirebaseUser user;
    private String ownerId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        user = FirebaseAuth.getInstance().getCurrentUser();
        boolean guest = user == null;
        ownerId = guest ? TaskEntity.OWNER_GUEST : user.getUid();
        setupNotificationPreferences();

        TextView nameText = findViewById(R.id.textSettingsName);
        TextView emailText = findViewById(R.id.textSettingsEmail);
        TextView syncText = findViewById(R.id.textSettingsSyncState);
        View editGuest = findViewById(R.id.buttonSettingsEditGuest);
        View signOut = findViewById(R.id.buttonSettingsSignOut);

        if (guest) {
            editGuest.setVisibility(View.VISIBLE);
            signOut.setVisibility(View.GONE);
        } else {
            editGuest.setVisibility(View.GONE);
            signOut.setVisibility(View.VISIBLE);
            nameText.setText(user.getDisplayName() == null ? "" : user.getDisplayName());
            emailText.setText(user.getEmail());
        }

        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            int taskCount = database.taskDao().getTasks(ownerId).size();
            if (guest) {
                ProfileEntity profile = database.profileDao().get(TaskEntity.OWNER_GUEST);
                final String guestName = profile == null ? "" : profile.fullName;
                final String guestEmail = profile == null || profile.email == null ? "" : profile.email;
                runOnUiThread(() -> {
                    nameText.setText(guestName);
                    emailText.setText(guestEmail);
                });
            }
            final int goalCount = database.goalDao().getAllGoals(ownerId).size();
            final int planCount = database.planDao().getAll(ownerId).size();
            final int noteCount = database.noteDao().getAll(ownerId).size();
            final int pendingCount = guest ? 0 : SyncActions.pendingCount(database, ownerId);
            final String taskLabel = getString(R.string.settings_local_tasks) + ": " + taskCount;
            final String goalLabel = getString(R.string.settings_local_goals) + ": " + goalCount;
            final String planLabel = getString(R.string.settings_local_plans) + ": " + planCount;
            final String noteLabel = getString(R.string.settings_local_notes) + ": " + noteCount;
            final String syncLabel = guest
                    ? getString(R.string.settings_sync_guest)
                    : (pendingCount == 0
                        ? getString(R.string.settings_sync_clear)
                        : getString(R.string.settings_sync_pending, pendingCount));
            runOnUiThread(() -> {
                ((TextView) findViewById(R.id.textSettingsTasks)).setText(taskLabel);
                ((TextView) findViewById(R.id.textSettingsGoals)).setText(goalLabel);
                ((TextView) findViewById(R.id.textSettingsPlans)).setText(planLabel);
                ((TextView) findViewById(R.id.textSettingsNotes)).setText(noteLabel);
                syncText.setText(syncLabel);
            });
        });

        editGuest.setOnClickListener(view -> {
            Intent intent = new Intent(this, GuestProfileActivity.class);
            intent.putExtra(GuestProfileActivity.EXTRA_EDIT, true);
            startActivity(intent);
        });
        signOut.setOnClickListener(view -> signOut());
        findViewById(R.id.textBackLink).setOnClickListener(view -> finish());
    }

    private void setupNotificationPreferences() {
        Switch master = findViewById(R.id.switchReminders);
        Switch tasks = findViewById(R.id.switchReminderTasks);
        Switch goals = findViewById(R.id.switchReminderGoals);
        Switch milestones = findViewById(R.id.switchReminderMilestones);
        Switch plans = findViewById(R.id.switchReminderPlans);

        master.setChecked(ReminderPreferences.isEnabled(this));
        tasks.setChecked(ReminderPreferences.isTypeEnabled(this, ReminderRules.TYPE_TASK));
        goals.setChecked(ReminderPreferences.isTypeEnabled(this, ReminderRules.TYPE_GOAL));
        milestones.setChecked(ReminderPreferences.isTypeEnabled(this, ReminderRules.TYPE_MILESTONE));
        plans.setChecked(ReminderPreferences.isTypeEnabled(this, ReminderRules.TYPE_PLAN));

        bindPreference(master, ReminderPreferences.KEY_MASTER);
        bindPreference(tasks, ReminderPreferences.KEY_TASKS);
        bindPreference(goals, ReminderPreferences.KEY_GOALS);
        bindPreference(milestones, ReminderPreferences.KEY_MILESTONES);
        bindPreference(plans, ReminderPreferences.KEY_PLANS);

        View permissionButton = findViewById(R.id.buttonNotificationPermission);
        permissionButton.setVisibility(Build.VERSION.SDK_INT >= 33 ? View.VISIBLE : View.GONE);
        permissionButton.setOnClickListener(view ->
                ReminderPreferences.requestPermission(this));
        updateNotificationStatus();
    }

    private void bindPreference(Switch view, String key) {
        view.setOnCheckedChangeListener((button, checked) -> {
            ReminderPreferences.write(this, key, checked);
            applyReminderPreferenceChange();
        });
    }

    private void applyReminderPreferenceChange() {
        executor.execute(() -> {
            ReminderScheduler.cancelAllForOwner(getApplicationContext(), ownerId);
            ReminderScheduler.rescheduleForOwner(getApplicationContext(), ownerId);
        });
    }

    private void updateNotificationStatus() {
        TextView status = findViewById(R.id.textNotificationStatus);
        status.setText(ReminderPreferences.hasPermission(this)
                ? R.string.settings_notification_status_allowed
                : R.string.settings_notification_status_blocked);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == ReminderPreferences.PERMISSION_REQUEST_CODE) {
            updateNotificationStatus();
            applyReminderPreferenceChange();
        }
    }

    private void signOut() {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current == null) {
            goToWelcome();
            return;
        }
        signOutCoordinator = new SignOutCoordinator(this, AppDatabase.get(this), current.getUid(),
                executor, new SignOutCoordinator.Callback() {
                    @Override
                    public void onSignedOut() {
                        goToWelcome();
                    }

                    @Override
                    public void onCancelled() {
                        // Stay on Settings so the user can resolve or inspect pending changes.
                    }
                });
        signOutCoordinator.start();
    }

    private void goToWelcome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (signOutCoordinator != null) {
            signOutCoordinator.cancel();
        }
        super.onDestroy();
    }
}
