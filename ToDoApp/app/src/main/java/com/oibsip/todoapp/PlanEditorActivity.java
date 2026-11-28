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

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Creates and edits plans, optionally linked to a goal. */
public class PlanEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_PLAN_ID = "extra_plan_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";

    private String ownerId;
    private String planId;
    private String presetGoalId;
    private PlanEntity currentPlan;
    private EditText titleField;
    private EditText objectiveField;
    private EditText descriptionField;
    private Spinner typeSpinner;
    private Spinner prioritySpinner;
    private Spinner goalSpinner;
    private TextView startDateText;
    private TextView endDateText;
    private TextView reminderText;
    private TextView errorText;
    private final List<GoalEntity> goals = new ArrayList<>();
    private long startDate;
    private long endDate;
    private long reminderAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_plan_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        planId = getIntent().getStringExtra(EXTRA_PLAN_ID);
        presetGoalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }

        titleField = findViewById(R.id.editPlanTitle);
        objectiveField = findViewById(R.id.editPlanObjective);
        descriptionField = findViewById(R.id.editPlanDescription);
        typeSpinner = findViewById(R.id.spinnerPlanType);
        prioritySpinner = findViewById(R.id.spinnerPlanPriority);
        goalSpinner = findViewById(R.id.spinnerPlanGoal);
        startDateText = findViewById(R.id.textPlanStart);
        endDateText = findViewById(R.id.textPlanEnd);
        reminderText = findViewById(R.id.textReminder);
        errorText = findViewById(R.id.textPlanError);

        typeSpinner.setAdapter(simpleAdapter(getResources().getStringArray(R.array.plan_types)));
        prioritySpinner.setAdapter(simpleAdapter(getResources().getStringArray(R.array.plan_priorities)));
        prioritySpinner.setSelection(1);

        findViewById(R.id.buttonPlanStart).setOnClickListener(view -> pickDate(true));
        findViewById(R.id.buttonPlanEnd).setOnClickListener(view -> pickDate(false));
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
        findViewById(R.id.buttonSavePlan).setOnClickListener(view -> save());
        findViewById(R.id.textPlanEditorBack).setOnClickListener(view -> finish());

        loadPlanAndGoals();
    }

    private ArrayAdapter<String> simpleAdapter(String[] values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private void loadPlanAndGoals() {
        Executors.newSingleThreadExecutor().execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            PlanEntity plan = planId == null ? null : database.planDao().getById(planId);
            if (planId != null && (plan == null || !ownerId.equals(plan.ownerId))) {
                runOnUiThread(this::finish);
                return;
            }
            List<GoalEntity> ownerGoals = database.goalDao().getAllGoals(ownerId);
            runOnUiThread(() -> {
                goals.clear();
                goals.addAll(ownerGoals);
                populateGoalSpinner(plan != null ? plan.goalId : presetGoalId);
                if (plan != null) {
                    applyPlan(plan);
                }
                if (planId != null) {
                    ((TextView) findViewById(R.id.textPlanEditorTitle)).setText(R.string.plan_edit);
                }
            });
        });
    }

    private void applyPlan(PlanEntity plan) {
        currentPlan = plan;
        titleField.setText(plan.title);
        objectiveField.setText(plan.objective);
        descriptionField.setText(plan.description);
        typeSpinner.setSelection(typeIndex(plan.type));
        prioritySpinner.setSelection(Math.max(0, Math.min(3, plan.priority)));
        startDate = plan.startDate;
        endDate = plan.endDate;
        reminderAt = plan.reminderAt;
        updateDateText(startDateText, startDate);
        updateDateText(endDateText, endDate);
        updateReminderText();
    }

    private void populateGoalSpinner(String selectedGoalId) {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.plan_no_goal));
        for (GoalEntity goal : goals) {
            labels.add(goal.title);
        }
        goalSpinner.setAdapter(simpleAdapter(labels.toArray(new String[0])));
        if (selectedGoalId != null) {
            for (int i = 0; i < goals.size(); i++) {
                if (selectedGoalId.equals(goals.get(i).id)) {
                    goalSpinner.setSelection(i + 1);
                    return;
                }
            }
        }
        goalSpinner.setSelection(0);
    }

    static int typeIndex(String type) {
        String[] values = {PlanEntity.TYPE_DAILY, PlanEntity.TYPE_WEEKLY,
                PlanEntity.TYPE_MONTHLY, PlanEntity.TYPE_LONG_TERM, PlanEntity.TYPE_CUSTOM};
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(type)) {
                return i;
            }
        }
        return values.length - 1;
    }

    static String typeValue(int index) {
        switch (index) {
            case 0:
                return PlanEntity.TYPE_DAILY;
            case 1:
                return PlanEntity.TYPE_WEEKLY;
            case 2:
                return PlanEntity.TYPE_MONTHLY;
            case 3:
                return PlanEntity.TYPE_LONG_TERM;
            default:
                return PlanEntity.TYPE_CUSTOM;
        }
    }

    private void pickDate(boolean isStart) {
        Calendar calendar = Calendar.getInstance();
        long value = isStart ? startDate : endDate;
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
                endDate = selected.getTimeInMillis();
                updateDateText(endDateText, endDate);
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
            errorText.setText(R.string.plan_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        if (startDate > 0 && endDate > 0 && endDate < startDate) {
            errorText.setText(R.string.plan_date_invalid);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        final String finalTitle = title;
        final String objective = objectiveField.getText().toString().trim();
        final String description = descriptionField.getText().toString().trim();
        final String type = typeValue(typeSpinner.getSelectedItemPosition());
        final int priority = prioritySpinner.getSelectedItemPosition();
        final int goalPosition = goalSpinner.getSelectedItemPosition();
        final String goalId = goalPosition > 0 && goalPosition <= goals.size()
                ? goals.get(goalPosition - 1).id : null;
        final long reminder = reminderAt;
        final long now = System.currentTimeMillis();
        Executors.newSingleThreadExecutor().execute(() -> {
            PlanEntity plan = currentPlan;
            if (plan == null) {
                plan = new PlanEntity();
                plan.id = UUID.randomUUID().toString();
                plan.ownerId = ownerId;
                plan.ownerType = TaskEntity.OWNER_GUEST.equals(ownerId) ? "guest" : "account";
                plan.createdAt = now;
            }
            plan.title = finalTitle;
            plan.objective = objective;
            plan.description = description;
            plan.type = type;
            plan.priority = priority;
            plan.goalId = goalId;
            plan.startDate = startDate;
            plan.endDate = endDate;
            plan.reminderAt = reminder;
            plan.updatedAt = now;
            plan.syncStatus = SyncActions.statusForUpdate(ownerId, plan.syncStatus);
            AppDatabase database = AppDatabase.get(this);
            database.planDao().insert(plan);
            ReminderScheduler.sync(this, ReminderRules.TYPE_PLAN, plan.id, plan.ownerId,
                    plan.title, plan.reminderAt, plan.completedAt <= 0);
            runOnUiThread(() -> {
                Toast.makeText(this, R.string.plan_saved_message, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }
}
