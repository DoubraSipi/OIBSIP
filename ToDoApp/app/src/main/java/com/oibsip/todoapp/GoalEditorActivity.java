package com.oibsip.todoapp;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Creates and edits goals. All goal records stay local-first in Room. */
public class GoalEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";

    private String ownerId;
    private String goalId;
    private GoalEntity currentGoal;
    private EditText titleField;
    private EditText descriptionField;
    private Spinner categorySpinner;
    private Spinner statusSpinner;
    private TextView startDateText;
    private TextView deadlineText;
    private TextView reminderText;
    private TextView errorText;
    private long startDate;
    private long deadline;
    private long reminderAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_goal_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        goalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }

        titleField = findViewById(R.id.editGoalTitle);
        descriptionField = findViewById(R.id.editGoalDescription);
        categorySpinner = findViewById(R.id.spinnerGoalCategory);
        statusSpinner = findViewById(R.id.spinnerGoalStatus);
        startDateText = findViewById(R.id.textGoalStart);
        deadlineText = findViewById(R.id.textGoalDeadline);
        reminderText = findViewById(R.id.textReminder);
        errorText = findViewById(R.id.textGoalError);

        categorySpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                getResources().getStringArray(R.array.goal_categories)));
        statusSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                getResources().getStringArray(R.array.goal_statuses)));
        statusSpinner.setSelection(1);

        findViewById(R.id.buttonGoalStart).setOnClickListener(view ->
                pickDate(true));
        findViewById(R.id.buttonGoalDeadline).setOnClickListener(view ->
                pickDate(false));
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
        findViewById(R.id.buttonSaveGoal).setOnClickListener(view -> save());
        findViewById(R.id.textGoalEditorBack).setOnClickListener(view -> finish());

        if (goalId != null) {
            ((TextView) findViewById(R.id.textGoalEditorTitle)).setText(R.string.goal_edit);
            Executors.newSingleThreadExecutor().execute(() -> {
                GoalEntity goal = AppDatabase.get(this).goalDao().getById(goalId);
                if (goal == null || !ownerId.equals(goal.ownerId)) {
                    runOnUiThread(this::finish);
                    return;
                }
                runOnUiThread(() -> applyGoal(goal));
            });
        }
    }

    private void applyGoal(GoalEntity goal) {
        currentGoal = goal;
        titleField.setText(goal.title);
        descriptionField.setText(goal.description);
        categorySpinner.setSelection(categoryIndex(goal.category));
        statusSpinner.setSelection(statusIndex(goal.status));
        startDate = goal.startDate;
        deadline = goal.deadline;
        reminderAt = goal.reminderAt;
        updateDateText(startDateText, startDate);
        updateDateText(deadlineText, deadline);
        updateReminderText();
    }

    private static int categoryIndex(String category) {
        String[] values = {"Personal", "Academic", "Career", "Financial",
                "Health and Fitness", "Learning", "Business", "Other"};
        for (int i = 0; i < values.length; i++) {
            if (values[i].equalsIgnoreCase(category == null ? "" : category)) {
                return i;
            }
        }
        return values.length - 1;
    }

    static int statusIndex(String status) {
        if (GoalEntity.STATUS_IN_PROGRESS.equals(status)) {
            return 1;
        }
        if (GoalEntity.STATUS_COMPLETED.equals(status)) {
            return 2;
        }
        if (GoalEntity.STATUS_ON_HOLD.equals(status)) {
            return 3;
        }
        return 0;
    }

    static String statusValue(int index) {
        switch (index) {
            case 1:
                return GoalEntity.STATUS_IN_PROGRESS;
            case 2:
                return GoalEntity.STATUS_COMPLETED;
            case 3:
                return GoalEntity.STATUS_ON_HOLD;
            default:
                return GoalEntity.STATUS_NOT_STARTED;
        }
    }

    private void pickDate(boolean isStart) {
        Calendar calendar = Calendar.getInstance();
        long value = isStart ? startDate : deadline;
        if (value > 0) {
            calendar.setTimeInMillis(value);
        }
        new DatePickerDialog(this, (DatePicker view, int year, int month, int day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            if (isStart) {
                startDate = selected.getTimeInMillis();
                updateDateText(startDateText, startDate);
            } else {
                deadline = selected.getTimeInMillis();
                updateDateText(deadlineText, deadline);
            }
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDateText(TextView view, long value) {
        view.setText(value > 0
                ? android.text.format.DateFormat.getDateFormat(this).format(new Date(value))
                : getString(R.string.goal_no_dates));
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
            errorText.setText(R.string.goal_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        if (startDate > 0 && deadline > 0 && deadline < startDate) {
            errorText.setText(R.string.goal_deadline_before_start);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        final String finalTitle = title;
        final String description = descriptionField.getText().toString().trim();
        final String category = categorySpinner.getSelectedItem().toString();
        final String status = statusValue(statusSpinner.getSelectedItemPosition());
        final long reminder = reminderAt;
        final long now = System.currentTimeMillis();
        Executors.newSingleThreadExecutor().execute(() -> {
            GoalEntity goal = currentGoal;
            if (goal == null) {
                goal = new GoalEntity();
                goal.id = UUID.randomUUID().toString();
                goal.ownerId = ownerId;
                goal.ownerType = TaskEntity.OWNER_GUEST.equals(ownerId) ? "guest" : "account";
                goal.createdAt = now;
            }
            goal.title = finalTitle;
            goal.description = description;
            goal.category = category;
            goal.status = status;
            goal.startDate = startDate;
            goal.deadline = deadline;
            goal.reminderAt = reminder;
            goal.updatedAt = now;
            goal.syncStatus = SyncActions.statusForUpdate(ownerId, goal.syncStatus);
            if (GoalEntity.STATUS_COMPLETED.equals(status)) {
                if (goal.completedAt <= 0) {
                    goal.completedAt = now;
                }
            } else {
                goal.completedAt = 0;
            }
            AppDatabase database = AppDatabase.get(this);
            database.goalDao().insert(goal);
            ReminderScheduler.sync(this, ReminderRules.TYPE_GOAL, goal.id, goal.ownerId,
                    goal.title, goal.reminderAt,
                    !GoalEntity.STATUS_COMPLETED.equals(goal.status));
            runOnUiThread(() -> {
                Toast.makeText(this, R.string.goal_saved_message, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }
}
