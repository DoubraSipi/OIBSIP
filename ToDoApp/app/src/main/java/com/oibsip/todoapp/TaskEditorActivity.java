package com.oibsip.todoapp;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Task editor with goal, target and status relationships. */
public class TaskEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";
    public static final String EXTRA_TARGET_ID = "extra_target_id";
    public static final String EXTRA_PLAN_ID = "extra_plan_id";

    private String ownerId;
    private String taskId;
    private String presetGoalId;
    private String presetTargetId;
    private String presetPlanId;
    private TaskEntity currentTask;
    private EditText titleField;
    private EditText descriptionField;
    private EditText categoryField;
    private Spinner prioritySpinner;
    private Spinner goalSpinner;
    private Spinner targetSpinner;
    private Spinner statusSpinner;
    private Spinner planSpinner;
    private Spinner planStepSpinner;
    private CheckBox completedCheck;
    private TextView dueDateText;
    private TextView reminderText;
    private TextView errorText;
    private final List<GoalEntity> goals = new ArrayList<>();
    private final List<TargetEntity> targets = new ArrayList<>();
    private final List<PlanEntity> plans = new ArrayList<>();
    private final List<PlanStepEntity> planSteps = new ArrayList<>();
    private final List<NoteEntity> notes = new ArrayList<>();
    private boolean initializing = true;
    private long dueDate;
    private long reminderAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        taskId = getIntent().getStringExtra(EXTRA_TASK_ID);
        presetGoalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        presetTargetId = getIntent().getStringExtra(EXTRA_TARGET_ID);
        presetPlanId = getIntent().getStringExtra(EXTRA_PLAN_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }

        titleField = findViewById(R.id.editTaskTitle);
        descriptionField = findViewById(R.id.editTaskDescription);
        categoryField = findViewById(R.id.editTaskCategory);
        prioritySpinner = findViewById(R.id.spinnerPriority);
        goalSpinner = findViewById(R.id.spinnerTaskGoal);
        targetSpinner = findViewById(R.id.spinnerTaskTarget);
        statusSpinner = findViewById(R.id.spinnerTaskStatus);
        planSpinner = findViewById(R.id.spinnerTaskPlan);
        planStepSpinner = findViewById(R.id.spinnerTaskPlanStep);
        dueDateText = findViewById(R.id.textDueDate);
        reminderText = findViewById(R.id.textReminder);
        completedCheck = findViewById(R.id.checkCompleted);
        errorText = findViewById(R.id.textError);

        prioritySpinner.setAdapter(simpleAdapter(getResources().getStringArray(R.array.priorities)));
        prioritySpinner.setSelection(1);
        statusSpinner.setAdapter(simpleAdapter(getResources().getStringArray(R.array.task_statuses)));

        statusSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!initializing) {
                    completedCheck.setChecked(position == 2);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        completedCheck.setOnCheckedChangeListener((button, checked) -> {
            if (!initializing && checked) {
                statusSpinner.setSelection(2);
            } else if (!initializing && statusSpinner.getSelectedItemPosition() == 2) {
                statusSpinner.setSelection(0);
            }
        });
        goalSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!initializing) {
                    populateTargetSpinner(null);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        planSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!initializing) {
                    populatePlanStepSpinner(null);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        if (taskId != null) {
            ((TextView) findViewById(R.id.textEditorTitle)).setText(R.string.edit_task);
            findViewById(R.id.buttonDeleteTask).setVisibility(View.VISIBLE);
        }

        findViewById(R.id.buttonPickDueDate).setOnClickListener(view -> pickDate());
        findViewById(R.id.buttonPickReminder).setOnClickListener(view -> pickReminder());
        findViewById(R.id.buttonClearReminder).setOnClickListener(view -> {
            reminderAt = 0;
            updateReminderText();
        });
        findViewById(R.id.buttonSaveTask).setOnClickListener(view -> save());
        findViewById(R.id.buttonDeleteTask).setOnClickListener(view -> deleteTask());
        findViewById(R.id.buttonAddTaskNote).setOnClickListener(view -> openNoteEditor(null));
        findViewById(R.id.textBackLink).setOnClickListener(view -> finish());

        updateReminderText();
        loadEditorData();
    }

    private ArrayAdapter<String> simpleAdapter(String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void loadEditorData() {
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            TaskEntity task = taskId == null ? null : database.taskDao().getById(taskId);
            if (taskId != null && (task == null || !ownerId.equals(task.ownerId))) {
                runOnUiThread(this::finish);
                return;
            }
            List<GoalEntity> ownerGoals = database.goalDao().getAllGoals(ownerId);
            List<TargetEntity> ownerTargets = database.targetDao().getForOwner(ownerId);
            List<PlanEntity> ownerPlans = database.planDao().getAll(ownerId);
            List<PlanStepEntity> ownerSteps = database.planStepDao().getForOwner(ownerId);
            List<NoteEntity> taskNotes = taskId == null
                    ? new ArrayList<>() : database.noteDao().getForTask(ownerId, taskId);
            runOnUiThread(() -> {
                goals.clear();
                goals.addAll(ownerGoals);
                targets.clear();
                targets.addAll(ownerTargets);
                plans.clear();
                plans.addAll(ownerPlans);
                planSteps.clear();
                planSteps.addAll(ownerSteps);
                notes.clear();
                notes.addAll(taskNotes);
                findViewById(R.id.sectionTaskNotes).setVisibility(
                        taskId == null ? View.GONE : View.VISIBLE);
                renderTaskNotes();
                if (task != null) {
                    applyTask(task);
                }
                String goalId = task != null && task.goalId != null ? task.goalId : presetGoalId;
                String targetId = task != null && task.targetId != null ? task.targetId : presetTargetId;
                String planId = task != null && task.planId != null ? task.planId : presetPlanId;
                String stepId = task != null ? task.planStepId : null;
                populateGoalSpinner(goalId, targetId);
                populatePlanSpinner(planId, stepId);
                initializing = false;
            });
        });
    }

    private void applyTask(TaskEntity task) {
        currentTask = task;
        titleField.setText(task.title);
        descriptionField.setText(task.description);
        categoryField.setText(task.category);
        prioritySpinner.setSelection(TaskRules.clampPriority(task.priority));
        dueDate = task.dueDate;
        reminderAt = task.reminderAt;
        completedCheck.setChecked(TaskRules.isCompleted(task));
        statusSpinner.setSelection(TaskRules.isCompleted(task)
                ? 2 : TaskRules.statusIndex(task.status));
        updateDueDateText();
        updateReminderText();
    }

    private static int statusIndex(String status) {
        return TaskRules.statusIndex(status);
    }

    private static String statusValue(int index) {
        return TaskRules.statusValue(index);
    }

    private void populateGoalSpinner(String selectedGoalId, String selectedTargetId) {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.task_no_goal));
        for (GoalEntity goal : goals) {
            labels.add(goal.title);
        }
        goalSpinner.setAdapter(simpleAdapter(labels.toArray(new String[0])));
        int selection = 0;
        if (selectedGoalId != null) {
            for (int i = 0; i < goals.size(); i++) {
                if (selectedGoalId.equals(goals.get(i).id)) {
                    selection = i + 1;
                    break;
                }
            }
        }
        goalSpinner.setSelection(selection);
        populateTargetSpinner(selectedTargetId);
    }

    private void populateTargetSpinner(String selectedTargetId) {
        String goalId = selectedGoalId();
        List<TargetEntity> available = new ArrayList<>();
        for (TargetEntity target : targets) {
            if (goalId != null && goalId.equals(target.goalId)) {
                available.add(target);
            }
        }
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.task_no_target));
        for (TargetEntity target : available) {
            labels.add(target.title);
        }
        targetSpinner.setAdapter(simpleAdapter(labels.toArray(new String[0])));
        int selection = 0;
        if (selectedTargetId != null) {
            for (int i = 0; i < available.size(); i++) {
                if (selectedTargetId.equals(available.get(i).id)) {
                    selection = i + 1;
                    break;
                }
            }
        }
        targetSpinner.setSelection(selection);
    }

    private String selectedGoalId() {
        int position = goalSpinner.getSelectedItemPosition();
        return position > 0 && position <= goals.size() ? goals.get(position - 1).id : null;
    }

    private String selectedTargetId() {
        String goalId = selectedGoalId();
        int position = targetSpinner.getSelectedItemPosition();
        if (goalId == null || position <= 0) {
            return null;
        }
        int index = 0;
        for (TargetEntity target : targets) {
            if (goalId.equals(target.goalId)) {
                index++;
                if (index == position) {
                    return target.id;
                }
            }
        }
        return null;
    }

    private void populatePlanSpinner(String selectedPlanId, String selectedStepId) {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.task_no_plan));
        for (PlanEntity plan : plans) {
            labels.add(plan.title);
        }
        planSpinner.setAdapter(simpleAdapter(labels.toArray(new String[0])));
        int selection = 0;
        if (selectedPlanId != null) {
            for (int i = 0; i < plans.size(); i++) {
                if (selectedPlanId.equals(plans.get(i).id)) {
                    selection = i + 1;
                    break;
                }
            }
        }
        planSpinner.setSelection(selection);
        populatePlanStepSpinner(selectedStepId);
    }

    private void populatePlanStepSpinner(String selectedStepId) {
        String planId = selectedPlanId();
        List<PlanStepEntity> available = new ArrayList<>();
        for (PlanStepEntity step : planSteps) {
            if (planId != null && planId.equals(step.planId)) {
                available.add(step);
            }
        }
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.task_no_plan_step));
        for (PlanStepEntity step : available) {
            labels.add(step.title);
        }
        planStepSpinner.setAdapter(simpleAdapter(labels.toArray(new String[0])));
        int selection = 0;
        if (selectedStepId != null) {
            for (int i = 0; i < available.size(); i++) {
                if (selectedStepId.equals(available.get(i).id)) {
                    selection = i + 1;
                    break;
                }
            }
        }
        planStepSpinner.setSelection(selection);
    }

    private String selectedPlanId() {
        int position = planSpinner.getSelectedItemPosition();
        return position > 0 && position <= plans.size() ? plans.get(position - 1).id : null;
    }

    private String selectedPlanStepId() {
        String planId = selectedPlanId();
        int position = planStepSpinner.getSelectedItemPosition();
        if (planId == null || position <= 0) {
            return null;
        }
        int index = 0;
        for (PlanStepEntity step : planSteps) {
            if (planId.equals(step.planId)) {
                index++;
                if (index == position) {
                    return step.id;
                }
            }
        }
        return null;
    }

    private void renderTaskNotes() {
        android.widget.LinearLayout container = findViewById(R.id.linearTaskNotes);
        container.removeAllViews();
        findViewById(R.id.textNoTaskNotes).setVisibility(
                notes.isEmpty() ? View.VISIBLE : View.GONE);
        for (NoteEntity note : notes) {
            View row = LayoutInflater.from(this).inflate(
                    R.layout.item_linked_note, container, false);
            ((TextView) row.findViewById(R.id.textLinkedNoteTitle)).setText(note.title);
            ((TextView) row.findViewById(R.id.textLinkedNoteSnippet)).setText(
                    note.body == null ? "" : note.body);
            row.findViewById(R.id.buttonOpenLinkedNote).setOnClickListener(view ->
                    openNoteEditor(note.id));
            container.addView(row);
        }
    }

    private void openNoteEditor(String noteId) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        intent.putExtra(NoteEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (noteId != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        } else {
            intent.putExtra(NoteEditorActivity.EXTRA_TASK_ID, taskId);
        }
        startActivity(intent);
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
                ? DateFormat.getDateFormat(this).format(new Date(dueDate))
                : getString(R.string.no_due_date));
    }

    private void pickReminder() {
        Calendar calendar = Calendar.getInstance();
        if (reminderAt > 0) {
            calendar.setTimeInMillis(reminderAt);
        }
        new DatePickerDialog(this, (DatePicker view, int year, int month, int day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            new TimePickerDialog(this, (android.widget.TimePicker picker, int hour, int minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);
                reminderAt = selected.getTimeInMillis();
                updateReminderText();
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void updateReminderText() {
        reminderText.setText(reminderAt > 0
                ? getString(R.string.reminder_set, java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                        .format(new Date(reminderAt)))
                : getString(R.string.no_reminder));
        findViewById(R.id.buttonClearReminder).setVisibility(
                reminderAt > 0 ? View.VISIBLE : View.GONE);
    }

    private void save() {
        String title = titleField.getText().toString().trim();
        if (title.isEmpty()) {
            errorText.setText(R.string.title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        final long now = System.currentTimeMillis();
        final String status = statusValue(statusSpinner.getSelectedItemPosition());
        final boolean done = statusSpinner.getSelectedItemPosition() == 2;
        final String goalId = selectedGoalId();
        final String targetId = selectedTargetId();
        final String planId = selectedPlanId();
        final String stepId = selectedPlanStepId();
        final String oldStepId = currentTask == null ? null : currentTask.planStepId;
        final long reminder = reminderAt;
        Executors.newSingleThreadExecutor().execute(() -> {
            TaskEntity task = currentTask;
            if (task == null) {
                task = new TaskEntity();
                task.id = UUID.randomUUID().toString();
                task.ownerId = ownerId;
                task.ownerType = TaskEntity.OWNER_GUEST.equals(ownerId) ? "guest" : "account";
                task.createdAt = now;
            }
            task.title = title;
            task.description = descriptionField.getText().toString().trim();
            task.category = categoryField.getText().toString().trim();
            task.priority = TaskRules.clampPriority(prioritySpinner.getSelectedItemPosition());
            // Start from the explicitly chosen status so completion normalisation keeps it.
            task.completed = false;
            task.status = status;
            task.goalId = goalId;
            task.targetId = targetId;
            task.planId = planId;
            task.planStepId = stepId;
            task.dueDate = dueDate;
            task.reminderAt = reminder;
            TaskRules.applyCompletion(task, done, now);
            task.syncStatus = SyncActions.statusForUpdate(ownerId, task.syncStatus);
            task.lastSyncedAt = 0L;

            AppDatabase database = AppDatabase.get(this);
            if (oldStepId != null && !oldStepId.equals(stepId)) {
                PlanStepEntity oldStep = database.planStepDao().getById(oldStepId);
                if (oldStep != null && task.id.equals(oldStep.taskId)) {
                    oldStep.taskId = null;
                    oldStep.updatedAt = now;
                    oldStep.syncStatus = SyncActions.statusForUpdate(ownerId,
                            oldStep.syncStatus);
                    database.planStepDao().update(oldStep);
                }
            }
            if (stepId != null) {
                PlanStepEntity step = database.planStepDao().getById(stepId);
                if (step != null && planId.equals(step.planId)) {
                    step.taskId = task.id;
                    step.updatedAt = now;
                    step.syncStatus = SyncActions.statusForUpdate(ownerId, step.syncStatus);
                    database.planStepDao().update(step);
                }
            }
            database.taskDao().insert(task);
            ReminderScheduler.sync(this, ReminderRules.TYPE_TASK, task.id, task.ownerId,
                    task.title, task.reminderAt, !TaskRules.isCompleted(task));
            runOnUiThread(this::finish);
        });
    }

    private void deleteTask() {
        if (taskId == null) {
            return;
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            ReminderScheduler.cancel(this, ReminderRules.TYPE_TASK, taskId);
            long now = System.currentTimeMillis();
            SyncActions.delete(database, SyncActions.TYPE_TASK, taskId, now);
            database.noteDao().clearTaskLinks(ownerId, taskId, now);
            runOnUiThread(this::finish);
        });
    }
}
