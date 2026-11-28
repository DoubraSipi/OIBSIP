package com.oibsip.todoapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Creates and edits goal milestones. */
public class MilestoneEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";
    public static final String EXTRA_MILESTONE_ID = "extra_milestone_id";

    private String ownerId;
    private String goalId;
    private String milestoneId;
    private MilestoneEntity currentMilestone;
    private EditText titleField;
    private EditText descriptionField;
    private TextView dueDateText;
    private TextView reminderText;
    private CheckBox completedCheck;
    private TextView errorText;
    private long dueDate;
    private long reminderAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_milestone_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        goalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        milestoneId = getIntent().getStringExtra(EXTRA_MILESTONE_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }
        if (goalId == null || goalId.trim().isEmpty()) {
            finish();
            return;
        }

        titleField = findViewById(R.id.editMilestoneTitle);
        descriptionField = findViewById(R.id.editMilestoneDescription);
        dueDateText = findViewById(R.id.textMilestoneDueDate);
        reminderText = findViewById(R.id.textReminder);
        completedCheck = findViewById(R.id.checkMilestoneCompleted);
        errorText = findViewById(R.id.textMilestoneError);

        findViewById(R.id.buttonMilestoneDueDate).setOnClickListener(view -> pickDate());
        findViewById(R.id.buttonPickReminder).setOnClickListener(view ->
                ReminderUi.pick(this, reminderAt, time -> {
                    reminderAt = time;
                    updateReminderText();
                }));
        findViewById(R.id.buttonClearReminder).setOnClickListener(view -> {
            reminderAt = 0;
            updateReminderText();
        });
        updateReminderText();
        findViewById(R.id.buttonSaveMilestone).setOnClickListener(view -> save());
        findViewById(R.id.textMilestoneBack).setOnClickListener(view -> finish());

        if (milestoneId != null) {
            ((TextView) findViewById(R.id.textMilestoneEditorTitle)).setText(R.string.milestone_edit);
            findViewById(R.id.buttonDeleteMilestoneEditor).setVisibility(View.VISIBLE);
            findViewById(R.id.buttonDeleteMilestoneEditor).setOnClickListener(view -> confirmDelete());
            Executors.newSingleThreadExecutor().execute(() -> {
                MilestoneEntity milestone = AppDatabase.get(this).milestoneDao().getById(milestoneId);
                if (milestone == null || !goalId.equals(milestone.goalId)) {
                    runOnUiThread(this::finish);
                    return;
                }
                runOnUiThread(() -> applyMilestone(milestone));
            });
        }
    }

    private void applyMilestone(MilestoneEntity milestone) {
        currentMilestone = milestone;
        titleField.setText(milestone.title);
        descriptionField.setText(milestone.description);
        completedCheck.setChecked(milestone.completed);
        dueDate = milestone.dueDate;
        reminderAt = milestone.reminderAt;
        updateDueDateText();
        updateReminderText();
    }

    private void pickDate() {
        Calendar calendar = Calendar.getInstance();
        if (dueDate > 0) {
            calendar.setTimeInMillis(dueDate);
        }
        new DatePickerDialog(this, (DatePicker view, int year, int month, int day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            dueDate = selected.getTimeInMillis();
            updateDueDateText();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDueDateText() {
        dueDateText.setText(dueDate > 0
                ? android.text.format.DateFormat.getDateFormat(this).format(new Date(dueDate))
                : getString(R.string.no_due_date));
    }

    private void updateReminderText() {
        reminderText.setText(reminderAt > 0
                ? getString(R.string.reminder_set, ReminderUi.format(this, reminderAt))
                : getString(R.string.no_reminder));
        findViewById(R.id.buttonClearReminder).setVisibility(
                reminderAt > 0 ? View.VISIBLE : View.GONE);
    }

    private void save() {
        String title = titleField.getText().toString().trim();
        if (title.isEmpty()) {
            errorText.setText(R.string.milestone_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        final String finalTitle = title;
        final String description = descriptionField.getText().toString().trim();
        final boolean done = completedCheck.isChecked();
        final long reminder = reminderAt;
        final long now = System.currentTimeMillis();
        Executors.newSingleThreadExecutor().execute(() -> {
            MilestoneEntity milestone = currentMilestone;
            if (milestone == null) {
                milestone = new MilestoneEntity();
                milestone.id = UUID.randomUUID().toString();
                milestone.goalId = goalId;
                milestone.ownerId = ownerId;
                milestone.createdAt = now;
            }
            milestone.title = finalTitle;
            milestone.description = description;
            milestone.dueDate = dueDate;
            milestone.completed = done;
            milestone.completedAt = done
                    ? (milestone.completedAt > 0 ? milestone.completedAt : now)
                    : 0;
            milestone.reminderAt = reminder;
            milestone.updatedAt = now;
            milestone.syncStatus = SyncActions.statusForUpdate(ownerId, milestone.syncStatus);
            AppDatabase database = AppDatabase.get(this);
            database.milestoneDao().insert(milestone);
            ReminderScheduler.sync(this, ReminderRules.TYPE_MILESTONE, milestone.id,
                    milestone.ownerId, milestone.title, milestone.reminderAt, !done);
            runOnUiThread(() -> {
                Toast.makeText(this,
                        milestoneId == null ? R.string.milestone_saved_message : R.string.milestone_updated_message,
                        Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.milestone_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.milestone_delete, (dialog, which) -> {
                    Executors.newSingleThreadExecutor().execute(() -> {
                        ReminderScheduler.cancel(this,
                                ReminderRules.TYPE_MILESTONE, milestoneId);
                        SyncActions.delete(AppDatabase.get(this), SyncActions.TYPE_MILESTONE,
                                milestoneId, System.currentTimeMillis());
                        runOnUiThread(this::finish);
                    });
                })
                .show();
    }
}
