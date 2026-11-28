package com.oibsip.todoapp;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Plan detail: objective, actionable steps, linked tasks and all plan actions. */
public class PlanDetailActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_PLAN_ID = "extra_plan_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String ownerId;
    private String planId;
    private PlanEntity plan;
    private LinearLayout stepsContainer;
    private LinearLayout notesContainer;
    private LinearLayout tasksContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_plan_detail);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        planId = getIntent().getStringExtra(EXTRA_PLAN_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }
        if (planId == null || planId.trim().isEmpty()) {
            finish();
            return;
        }

        stepsContainer = findViewById(R.id.linearSteps);
        notesContainer = findViewById(R.id.linearPlanNotes);
        tasksContainer = findViewById(R.id.linearPlanTasks);

        findViewById(R.id.buttonPlanDetailEdit).setOnClickListener(view -> openPlanEditor());
        findViewById(R.id.buttonPlanDetailArchive).setOnClickListener(view -> toggleArchive());
        findViewById(R.id.buttonPlanDetailDelete).setOnClickListener(view -> confirmDeletePlan());
        findViewById(R.id.buttonAddStep).setOnClickListener(view -> openStepEditor(null));
        findViewById(R.id.buttonAddPlanNote).setOnClickListener(view -> openNoteEditor(null));
        findViewById(R.id.buttonAddPlanTask).setOnClickListener(view -> openTaskEditor(null));
        findViewById(R.id.textPlanDetailBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (planId != null) {
            load();
        }
    }

    private void load() {
        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            PlanEntity found = database.planDao().getById(planId);
            if (found == null || !ownerId.equals(found.ownerId)) {
                runOnUiThread(this::finish);
                return;
            }
            final List<PlanStepEntity> steps = database.planStepDao().getForPlan(planId);
            final List<NoteEntity> notes = database.noteDao().getForPlan(ownerId, planId);
            final List<TaskEntity> tasks = database.taskDao().getForPlan(ownerId, planId);
            final String goalTitle = found.goalId == null
                    ? "" : titleOfGoal(database.goalDao().getById(found.goalId));
            final int percent = PlanProgress.percent(found, steps);
            runOnUiThread(() -> {
                plan = found;
                applyPlan(percent, goalTitle);
                renderSteps(steps);
                renderNotes(notes);
                renderTasks(tasks);
            });
        });
    }

    private static String titleOfGoal(GoalEntity goal) {
        return goal == null ? "" : goal.title;
    }

    private void applyPlan(int percent, String goalTitle) {
        ((TextView) findViewById(R.id.textPlanDetailTitle)).setText(plan.title);
        StringBuilder meta = new StringBuilder();
        String[] types = getResources().getStringArray(R.array.plan_types);
        meta.append(types[Math.max(0, Math.min(types.length - 1,
                PlanEditorActivity.typeIndex(plan.type)))]);
        meta.append("  |  ");
        meta.append(statusLabel());
        String[] priorities = getResources().getStringArray(R.array.plan_priorities);
        meta.append("  |  ");
        meta.append(priorities[Math.max(0, Math.min(priorities.length - 1, plan.priority))]);
        if (plan.startDate > 0 || plan.endDate > 0) {
            meta.append("  |  ");
            meta.append(dateRange(plan.startDate, plan.endDate));
        }
        ((TextView) findViewById(R.id.textPlanDetailMeta)).setText(meta.toString());
        ((TextView) findViewById(R.id.textPlanDetailObjective)).setText(
                plan.objective == null || plan.objective.isEmpty() ? "" : plan.objective);
        ((TextView) findViewById(R.id.textPlanDetailDescription)).setText(
                plan.description == null || plan.description.isEmpty() ? "" : plan.description);
        ((TextView) findViewById(R.id.textPlanDetailGoal)).setText(
                goalTitle.isEmpty() ? "" : getString(R.string.plan_linked_goal) + ": " + goalTitle);
        ((ProgressBar) findViewById(R.id.progressPlanDetail)).setProgress(percent);
        ((TextView) findViewById(R.id.textPlanDetailPercent)).setText(
                getString(R.string.plan_percent, percent));
        ((Button) findViewById(R.id.buttonPlanDetailArchive)).setText(
                plan.archived ? R.string.plan_restore : R.string.plan_archive);
    }

    private String statusLabel() {
        long now = System.currentTimeMillis();
        if (plan.archived) {
            return getString(R.string.plan_status_archived);
        }
        if (PlanProgress.isCompleted(plan)) {
            return getString(R.string.plan_status_completed);
        }
        if (PlanProgress.isUpcoming(plan, now)) {
            return getString(R.string.plan_status_upcoming);
        }
        return getString(R.string.plan_status_active);
    }

    private String dateRange(long start, long end) {
        java.text.DateFormat format = android.text.format.DateFormat.getDateFormat(this);
        String startText = start > 0 ? format.format(new Date(start)) : "…";
        String endText = end > 0 ? format.format(new Date(end)) : "…";
        return getString(R.string.plan_dates, startText, endText);
    }

    private void renderSteps(List<PlanStepEntity> steps) {
        stepsContainer.removeAllViews();
        findViewById(R.id.textNoSteps).setVisibility(steps.isEmpty() ? View.VISIBLE : View.GONE);
        for (PlanStepEntity step : steps) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_plan_step, stepsContainer, false);
            ((TextView) row.findViewById(R.id.textStepTitle)).setText(step.title);
            StringBuilder meta = new StringBuilder();
            String[] priorities = getResources().getStringArray(R.array.plan_priorities);
            meta.append(priorities[Math.max(0, Math.min(priorities.length - 1, step.priority))]);
            if (step.dueDate > 0) {
                meta.append("  |  ");
                meta.append(android.text.format.DateFormat.getDateFormat(this)
                        .format(new Date(step.dueDate)));
            }
            if (step.taskId != null) {
                meta.append("  |  ");
                meta.append(getString(R.string.step_task));
            }
            ((TextView) row.findViewById(R.id.textStepMeta)).setText(meta.toString());
            CheckBox check = row.findViewById(R.id.checkStep);
            check.setChecked(step.completed);
            check.setOnCheckedChangeListener((button, checked) -> {
                long now = System.currentTimeMillis();
                PlanStepEntity update = step;
                update.completed = checked;
                update.completedAt = checked ? (update.completedAt > 0 ? update.completedAt : now) : 0;
                update.updatedAt = now;
                update.syncStatus = SyncActions.statusForUpdate(ownerId, update.syncStatus);
                executor.execute(() -> {
                    AppDatabase database = AppDatabase.get(this);
                    database.planStepDao().update(update);
                    PlanCompletion.sync(this, database, planId, now);
                    runOnUiThread(this::load);
                });
            });
            row.findViewById(R.id.textStepTitle).setOnClickListener(view ->
                    openStepEditor(step.id));
            row.findViewById(R.id.buttonDeleteStep).setOnClickListener(view ->
                    confirmDeleteStep(step));
            stepsContainer.addView(row);
        }
    }

    private void renderNotes(List<NoteEntity> notes) {
        notesContainer.removeAllViews();
        findViewById(R.id.textNoPlanNotes).setVisibility(
                notes.isEmpty() ? View.VISIBLE : View.GONE);
        for (NoteEntity note : notes) {
            View row = LayoutInflater.from(this).inflate(
                    R.layout.item_linked_note, notesContainer, false);
            ((TextView) row.findViewById(R.id.textLinkedNoteTitle)).setText(note.title);
            ((TextView) row.findViewById(R.id.textLinkedNoteSnippet)).setText(
                    note.body == null ? "" : note.body);
            row.findViewById(R.id.buttonOpenLinkedNote).setOnClickListener(view ->
                    openNoteEditor(note.id));
            notesContainer.addView(row);
        }
    }

    private void renderTasks(List<TaskEntity> tasks) {
        tasksContainer.removeAllViews();
        findViewById(R.id.textNoPlanTasks).setVisibility(tasks.isEmpty() ? View.VISIBLE : View.GONE);
        for (TaskEntity task : tasks) {
            View row = LayoutInflater.from(this).inflate(
                    R.layout.item_linked_task, tasksContainer, false);
            ((TextView) row.findViewById(R.id.textLinkedTaskTitle)).setText(task.title
                    + (task.completed ? "  ✓" : ""));
            row.findViewById(R.id.buttonOpenLinkedTask).setOnClickListener(view ->
                    openTaskEditor(task.id));
            tasksContainer.addView(row);
        }
    }

    private void openPlanEditor() {
        Intent intent = new Intent(this, PlanEditorActivity.class);
        intent.putExtra(PlanEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(PlanEditorActivity.EXTRA_PLAN_ID, planId);
        startActivity(intent);
    }

    private void openStepEditor(String stepId) {
        Intent intent = new Intent(this, StepEditorActivity.class);
        intent.putExtra(StepEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(StepEditorActivity.EXTRA_PLAN_ID, planId);
        if (stepId != null) {
            intent.putExtra(StepEditorActivity.EXTRA_STEP_ID, stepId);
        }
        startActivity(intent);
    }

    private void openNoteEditor(String noteId) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        intent.putExtra(NoteEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (noteId != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        } else {
            intent.putExtra(NoteEditorActivity.EXTRA_PLAN_ID, planId);
        }
        startActivity(intent);
    }

    private void openTaskEditor(String taskId) {
        Intent intent = new Intent(this, TaskEditorActivity.class);
        intent.putExtra(TaskEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (taskId != null) {
            intent.putExtra(TaskEditorActivity.EXTRA_TASK_ID, taskId);
        } else {
            intent.putExtra(TaskEditorActivity.EXTRA_PLAN_ID, planId);
        }
        startActivity(intent);
    }

    private void toggleArchive() {
        final boolean archived = !plan.archived;
        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            long now = System.currentTimeMillis();
            database.planDao().setArchived(planId, archived, now);
            PlanEntity updated = database.planDao().getById(planId);
            if (archived) {
                ReminderScheduler.cancel(this, ReminderRules.TYPE_PLAN, planId);
            } else if (updated != null) {
                ReminderScheduler.sync(this, ReminderRules.TYPE_PLAN, updated.id,
                        updated.ownerId, updated.title, updated.reminderAt,
                        updated.completedAt <= 0);
            }
            runOnUiThread(() -> {
                Toast.makeText(this, archived
                        ? R.string.plan_archived_message : R.string.plan_restored_message,
                        Toast.LENGTH_SHORT).show();
                load();
            });
        });
    }

    private void confirmDeletePlan() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.plan_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.plan_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        long now = System.currentTimeMillis();
                        ReminderScheduler.cancel(this, ReminderRules.TYPE_PLAN, planId);
                        SyncActions.deletePlanCascade(database, ownerId, planId, now);
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.plan_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    });
                })
                .show();
    }

    private void confirmDeleteStep(PlanStepEntity step) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.step_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.step_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        if (step.taskId != null) {
                            TaskEntity task = database.taskDao().getById(step.taskId);
                            if (task != null && ownerId.equals(task.ownerId)) {
                                database.taskDao().clearPlanLink(step.taskId, System.currentTimeMillis());
                            }
                        }
                        SyncActions.delete(database, SyncActions.TYPE_STEP, step.id,
                                System.currentTimeMillis());
                        PlanCompletion.sync(this, database, planId,
                                System.currentTimeMillis());
                        runOnUiThread(this::load);
                    });
                })
                .show();
    }
}
