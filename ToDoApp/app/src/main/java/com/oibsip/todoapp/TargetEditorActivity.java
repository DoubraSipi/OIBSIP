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
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Creates, edits and quick-updates measurable targets for one goal. */
public class TargetEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";
    public static final String EXTRA_TARGET_ID = "extra_target_id";

    private String ownerId;
    private String goalId;
    private String targetId;
    private TargetEntity currentTarget;
    private EditText titleField;
    private EditText descriptionField;
    private EditText targetValueField;
    private EditText currentValueField;
    private EditText unitField;
    private TextView deadlineText;
    private CheckBox completedCheck;
    private TextView errorText;
    private long deadline;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_target_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        goalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        targetId = getIntent().getStringExtra(EXTRA_TARGET_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }
        if (goalId == null || goalId.trim().isEmpty()) {
            finish();
            return;
        }

        titleField = findViewById(R.id.editTargetTitle);
        descriptionField = findViewById(R.id.editTargetDescription);
        targetValueField = findViewById(R.id.editTargetValue);
        currentValueField = findViewById(R.id.editCurrentValue);
        unitField = findViewById(R.id.editTargetUnit);
        deadlineText = findViewById(R.id.textTargetDeadline);
        completedCheck = findViewById(R.id.checkTargetCompleted);
        errorText = findViewById(R.id.textTargetError);

        findViewById(R.id.buttonTargetDeadline).setOnClickListener(view -> pickDate());
        findViewById(R.id.buttonSaveTarget).setOnClickListener(view -> save());
        findViewById(R.id.textTargetBack).setOnClickListener(view -> finish());

        if (targetId != null) {
            ((TextView) findViewById(R.id.textTargetEditorTitle)).setText(R.string.target_edit);
            findViewById(R.id.buttonDeleteTargetEditor).setVisibility(View.VISIBLE);
            findViewById(R.id.buttonDeleteTargetEditor).setOnClickListener(view -> confirmDelete());
            Executors.newSingleThreadExecutor().execute(() -> {
                TargetEntity target = AppDatabase.get(this).targetDao().getById(targetId);
                if (target == null || !goalId.equals(target.goalId)) {
                    runOnUiThread(this::finish);
                    return;
                }
                runOnUiThread(() -> applyTarget(target));
            });
        }
    }

    private void applyTarget(TargetEntity target) {
        currentTarget = target;
        titleField.setText(target.title);
        descriptionField.setText(target.description);
        targetValueField.setText(formatNumber(target.targetValue));
        currentValueField.setText(formatNumber(target.currentValue));
        unitField.setText(target.unit);
        completedCheck.setChecked(target.completed);
        deadline = target.deadline;
        updateDeadlineText();
        if (getIntent().getBooleanExtra("extra_focus_progress", false)) {
            currentValueField.requestFocus();
            currentValueField.setSelection(currentValueField.getText().length());
        }
    }

    private static String formatNumber(double value) {
        return String.format(Locale.US, "%s", value == (long) value
                ? String.valueOf((long) value) : String.valueOf(value));
    }

    private void pickDate() {
        Calendar calendar = Calendar.getInstance();
        if (deadline > 0) {
            calendar.setTimeInMillis(deadline);
        }
        new DatePickerDialog(this, (DatePicker view, int year, int month, int day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            deadline = selected.getTimeInMillis();
            updateDeadlineText();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateDeadlineText() {
        deadlineText.setText(deadline > 0
                ? android.text.format.DateFormat.getDateFormat(this).format(new Date(deadline))
                : getString(R.string.no_due_date));
    }

    private double number(EditText field, double fallback) {
        String raw = field.getText().toString().trim().replace(",", ".");
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException error) {
            return Double.NaN;
        }
    }

    private void save() {
        String title = titleField.getText().toString().trim();
        double targetValue = number(targetValueField, Double.NaN);
        double currentValue = number(currentValueField, 0);
        if (title.isEmpty()) {
            errorText.setText(R.string.target_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        if (Double.isNaN(targetValue) || targetValue <= 0) {
            errorText.setText(R.string.target_value_invalid);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        if (Double.isNaN(currentValue) || currentValue < 0) {
            errorText.setText(R.string.target_current_invalid);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        final String finalTitle = title;
        final String description = descriptionField.getText().toString().trim();
        final String unit = unitField.getText().toString().trim();
        final boolean done = completedCheck.isChecked();
        final long now = System.currentTimeMillis();
        Executors.newSingleThreadExecutor().execute(() -> {
            TargetEntity target = currentTarget;
            if (target == null) {
                target = new TargetEntity();
                target.id = UUID.randomUUID().toString();
                target.goalId = goalId;
                target.ownerId = ownerId;
                target.createdAt = now;
            }
            target.title = finalTitle;
            target.description = description;
            target.targetValue = targetValue;
            target.currentValue = currentValue;
            target.unit = unit;
            target.deadline = deadline;
            target.completed = done;
            target.updatedAt = now;
            target.syncStatus = SyncActions.statusForUpdate(ownerId, target.syncStatus);
            AppDatabase.get(this).targetDao().insert(target);
            runOnUiThread(() -> {
                Toast.makeText(this,
                        targetId == null ? R.string.target_saved_message : R.string.target_updated_message,
                        Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.target_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.target_delete, (dialog, which) -> {
                    Executors.newSingleThreadExecutor().execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        long now = System.currentTimeMillis();
                        database.taskDao().clearTargetLinks(ownerId, targetId, now);
                        SyncActions.delete(database, SyncActions.TYPE_TARGET, targetId, now);
                        runOnUiThread(this::finish);
                    });
                })
                .show();
    }
}
