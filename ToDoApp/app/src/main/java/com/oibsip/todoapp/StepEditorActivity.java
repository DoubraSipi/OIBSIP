package com.oibsip.todoapp;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Adds and edits actionable plan steps, including an optional linked task. */
public class StepEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_PLAN_ID = "extra_plan_id";
    public static final String EXTRA_STEP_ID = "extra_step_id";

    private String ownerId;
    private String planId;
    private String stepId;
    private PlanStepEntity currentStep;
    private EditText titleField;
    private EditText descriptionField;
    private Spinner prioritySpinner;
    private Spinner taskSpinner;
    private TextView dueDateText;
    private CheckBox completedCheck;
    private TextView errorText;
    private final List<TaskEntity> tasks = new ArrayList<>();
    private long dueDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_step_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        planId = getIntent().getStringExtra(EXTRA_PLAN_ID);
        stepId = getIntent().getStringExtra(EXTRA_STEP_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }
        if (planId == null || planId.trim().isEmpty()) {
            finish();
            return;
        }

        titleField = findViewById(R.id.editStepTitle);
        descriptionField = findViewById(R.id.editStepDescription);
        prioritySpinner = findViewById(R.id.spinnerStepPriority);
        taskSpinner = findViewById(R.id.spinnerStepTask);
        dueDateText = findViewById(R.id.textStepDueDate);
        completedCheck = findViewById(R.id.checkStepCompleted);
        errorText = findViewById(R.id.textStepError);

        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                getResources().getStringArray(R.array.plan_priorities));
        priorityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        prioritySpinner.setAdapter(priorityAdapter);
        prioritySpinner.setSelection(1);

        findViewById(R.id.buttonStepDueDate).setOnClickListener(view -> pickDate());
        findViewById(R.id.buttonSaveStep).setOnClickListener(view -> save());
        findViewById(R.id.textStepEditorBack).setOnClickListener(view -> finish());

        if (stepId != null) {
            ((TextView) findViewById(R.id.textStepEditorTitle)).setText(R.string.step_edit);
            findViewById(R.id.buttonDeleteStepEditor).setVisibility(View.VISIBLE);
            findViewById(R.id.buttonDeleteStepEditor).setOnClickListener(view -> confirmDelete());
        }
        loadStepAndTasks();
    }

    private void loadStepAndTasks() {
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            PlanStepEntity step = stepId == null ? null : database.planStepDao().getById(stepId);
            if (stepId != null && (step == null || !planId.equals(step.planId))) {
                runOnUiThread(this::finish);
                return;
            }
            List<TaskEntity> ownerTasks = database.taskDao().getTasks(ownerId);
            runOnUiThread(() -> {
                tasks.clear();
                tasks.addAll(ownerTasks);
                populateTaskSpinner(step == null ? null : step.taskId);
                if (step != null) {
                    applyStep(step);
                }
            });
        });
    }

    private void applyStep(PlanStepEntity step) {
        currentStep = step;
        titleField.setText(step.title);
        descriptionField.setText(step.description);
        prioritySpinner.setSelection(Math.max(0, Math.min(3, step.priority)));
        completedCheck.setChecked(step.completed);
        dueDate = step.dueDate;
        updateDueDateText();
    }

    private void populateTaskSpinner(String selectedTaskId) {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.step_no_task));
        for (TaskEntity task : tasks) {
            labels.add(task.title);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, labels.toArray(new String[0]));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        taskSpinner.setAdapter(adapter);
        if (selectedTaskId != null) {
            for (int i = 0; i < tasks.size(); i++) {
                if (selectedTaskId.equals(tasks.get(i).id)) {
                    taskSpinner.setSelection(i + 1);
                    return;
                }
            }
        }
        taskSpinner.setSelection(0);
    }

    private String selectedTaskId() {
        int position = taskSpinner.getSelectedItemPosition();
        return position > 0 && position <= tasks.size() ? tasks.get(position - 1).id : null;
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

    private void save() {
        String title = titleField.getText().toString().trim();
        if (title.isEmpty()) {
            errorText.setText(R.string.step_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        final String finalTitle = title;
        final String description = descriptionField.getText().toString().trim();
        final int priority = prioritySpinner.getSelectedItemPosition();
        final boolean done = completedCheck.isChecked();
        final String newTaskId = selectedTaskId();
        final long now = System.currentTimeMillis();
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            PlanStepEntity step = currentStep;
            String oldTaskId = step == null ? null : step.taskId;
            if (step == null) {
                step = new PlanStepEntity();
                step.id = UUID.randomUUID().toString();
                step.planId = planId;
                step.ownerId = ownerId;
                step.position = database.planStepDao().getForPlan(planId).size();
                step.createdAt = now;
            }
            step.title = finalTitle;
            step.description = description;
            step.priority = priority;
            step.dueDate = dueDate;
            step.completed = done;
            step.completedAt = done ? (step.completedAt > 0 ? step.completedAt : now) : 0;
            step.taskId = newTaskId;
            step.updatedAt = now;
            step.syncStatus = SyncActions.statusForUpdate(ownerId, step.syncStatus);
            database.planStepDao().insert(step);
            relinkTask(database, oldTaskId, newTaskId, step.id, now);
            PlanCompletion.sync(this, database, planId, now);
            runOnUiThread(() -> {
                Toast.makeText(this, R.string.step_saved_message, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void relinkTask(AppDatabase database, String oldTaskId, String newTaskId,
                            String stepIdValue, long now) {
        if (oldTaskId != null && !oldTaskId.equals(newTaskId)) {
            TaskEntity oldTask = database.taskDao().getById(oldTaskId);
            if (oldTask != null && ownerId.equals(oldTask.ownerId)) {
                database.taskDao().clearPlanLink(oldTaskId, now);
            }
        }
        if (newTaskId != null) {
            TaskEntity task = database.taskDao().getById(newTaskId);
            if (task != null && ownerId.equals(task.ownerId)) {
                database.taskDao().setPlanLink(newTaskId, planId, stepIdValue, now);
            }
        }
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.step_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.step_delete, (dialog, which) -> {
                    Executors.newSingleThreadExecutor().execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        PlanStepEntity step = database.planStepDao().getById(stepId);
                        if (step != null) {
                            if (step.taskId != null) {
                                TaskEntity task = database.taskDao().getById(step.taskId);
                                if (task != null && ownerId.equals(task.ownerId)) {
                                    database.taskDao().clearPlanLink(step.taskId, System.currentTimeMillis());
                                }
                            }
                            SyncActions.delete(database, SyncActions.TYPE_STEP, stepId,
                                    System.currentTimeMillis());
                            PlanCompletion.sync(this, database, planId,
                                    System.currentTimeMillis());
                        }
                        runOnUiThread(this::finish);
                    });
                })
                .show();
    }
}
