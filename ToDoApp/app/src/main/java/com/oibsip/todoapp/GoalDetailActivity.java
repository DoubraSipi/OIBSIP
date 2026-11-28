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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Goal detail: targets, milestones, linked tasks and all goal actions. */
public class GoalDetailActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String ownerId;
    private String goalId;
    private GoalEntity goal;
    private LinearLayout targetsContainer;
    private LinearLayout milestonesContainer;
    private LinearLayout plansContainer;
    private LinearLayout notesContainer;
    private LinearLayout tasksContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_goal_detail);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        goalId = getIntent().getStringExtra(EXTRA_GOAL_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }
        if (goalId == null || goalId.trim().isEmpty()) {
            finish();
            return;
        }

        targetsContainer = findViewById(R.id.linearTargets);
        milestonesContainer = findViewById(R.id.linearMilestones);
        plansContainer = findViewById(R.id.linearLinkedPlans);
        notesContainer = findViewById(R.id.linearLinkedNotes);
        tasksContainer = findViewById(R.id.linearTasks);

        findViewById(R.id.buttonDetailEdit).setOnClickListener(view -> openGoalEditor());
        findViewById(R.id.buttonDetailArchive).setOnClickListener(view -> toggleArchive());
        findViewById(R.id.buttonDetailDelete).setOnClickListener(view -> confirmDeleteGoal());
        findViewById(R.id.buttonAddTarget).setOnClickListener(view -> openTargetEditor(null, false));
        findViewById(R.id.buttonAddMilestone).setOnClickListener(view -> openMilestoneEditor(null));
        findViewById(R.id.buttonAddGoalPlan).setOnClickListener(view -> openPlanEditor());
        findViewById(R.id.buttonAddGoalNote).setOnClickListener(view -> openNoteEditor(null));
        findViewById(R.id.buttonAddGoalTask).setOnClickListener(view -> openTaskEditor(null));
        findViewById(R.id.textDetailBack).setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (goalId != null) {
            load();
        }
    }

    private void load() {
        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            GoalEntity found = database.goalDao().getById(goalId);
            if (found == null || !ownerId.equals(found.ownerId)) {
                runOnUiThread(this::finish);
                return;
            }
            final List<TargetEntity> targets = database.targetDao().getForGoal(goalId);
            final List<MilestoneEntity> milestones = database.milestoneDao().getForGoal(goalId);
            final List<PlanEntity> plans = database.planDao().getForGoal(ownerId, goalId);
            for (PlanEntity plan : plans) {
                plan.percent = PlanProgress.percent(plan,
                        database.planStepDao().getForPlan(plan.id));
            }
            final List<NoteEntity> notes = database.noteDao().getForGoal(ownerId, goalId);
            final List<TaskEntity> tasks = database.taskDao().getForGoal(ownerId, goalId);
            final int percent = GoalProgress.percent(found, targets, milestones);
            runOnUiThread(() -> {
                goal = found;
                applyGoal(percent);
                renderTargets(targets);
                renderMilestones(milestones);
                renderPlans(plans);
                renderNotes(notes);
                renderTasks(tasks);
            });
        });
    }

    private void applyGoal(int percent) {
        ((TextView) findViewById(R.id.textDetailTitle)).setText(goal.title);
        StringBuilder meta = new StringBuilder();
        if (goal.category != null && !goal.category.isEmpty()) {
            meta.append(goal.category);
        }
        if (meta.length() > 0) {
            meta.append("  |  ");
        }
        meta.append(GoalAdapter.statusLabel(this, goal.status));
        if (goal.deadline > 0) {
            meta.append("  |  ");
            meta.append(getString(R.string.goal_deadline));
            meta.append(" ");
            meta.append(android.text.format.DateFormat.getDateFormat(this)
                    .format(new Date(goal.deadline)));
        }
        if (goal.archived) {
            meta.append("  |  ");
            meta.append(getString(R.string.goal_archived));
        }
        ((TextView) findViewById(R.id.textDetailMeta)).setText(meta.toString());
        ((TextView) findViewById(R.id.textDetailDescription)).setText(
                goal.description == null || goal.description.isEmpty()
                        ? "" : goal.description);
        ((ProgressBar) findViewById(R.id.progressDetailGoal)).setProgress(percent);
        ((TextView) findViewById(R.id.textDetailPercent)).setText(
                getString(R.string.goal_percent, percent));
        ((Button) findViewById(R.id.buttonDetailArchive)).setText(
                goal.archived ? R.string.goal_restore : R.string.goal_archive);
    }

    private void renderTargets(List<TargetEntity> targets) {
        targetsContainer.removeAllViews();
        findViewById(R.id.textNoTargets).setVisibility(
                targets.isEmpty() ? View.VISIBLE : View.GONE);
        for (TargetEntity target : targets) {
            View row = LayoutInflater.from(this).inflate(R.layout.item_target, targetsContainer, false);
            ((TextView) row.findViewById(R.id.textTargetTitle)).setText(target.title);
            double ratio = target.targetValue > 0
                    ? Math.min(1, Math.max(0, target.currentValue / target.targetValue)) : 0;
            if (target.completed) {
                ratio = 1;
            }
            int percent = (int) Math.round(ratio * 100);
            ((TextView) row.findViewById(R.id.textTargetProgress)).setText(
                    getString(R.string.target_progress, format(target.currentValue),
                            format(target.targetValue), nullToEmpty(target.unit))
                            + "  |  " + percent + "%");
            ((ProgressBar) row.findViewById(R.id.progressTarget)).setProgress(percent);
            row.findViewById(R.id.textTargetTitle).setOnClickListener(view ->
                    openTargetEditor(target.id, false));
            row.findViewById(R.id.buttonUpdateTarget).setOnClickListener(view ->
                    openTargetEditor(target.id, true));
            row.findViewById(R.id.buttonDeleteTarget).setOnClickListener(view ->
                    confirmDeleteTarget(target.id));
            targetsContainer.addView(row);
        }
    }

    private void renderMilestones(List<MilestoneEntity> milestones) {
        milestonesContainer.removeAllViews();
        findViewById(R.id.textNoMilestones).setVisibility(
                milestones.isEmpty() ? View.VISIBLE : View.GONE);
        for (MilestoneEntity milestone : milestones) {
            View row = LayoutInflater.from(this).inflate(
                    R.layout.item_milestone, milestonesContainer, false);
            ((TextView) row.findViewById(R.id.textMilestoneTitle)).setText(milestone.title);
            StringBuilder meta = new StringBuilder();
            if (milestone.dueDate > 0) {
                meta.append(android.text.format.DateFormat.getDateFormat(this)
                        .format(new Date(milestone.dueDate)));
            } else {
                meta.append(getString(R.string.no_due_date));
            }
            if (milestone.completed && milestone.completedAt > 0) {
                meta.append("  |  ");
                meta.append(getString(R.string.milestone_completed_on,
                        android.text.format.DateFormat.getDateFormat(this)
                                .format(new Date(milestone.completedAt))));
            }
            ((TextView) row.findViewById(R.id.textMilestoneMeta)).setText(meta.toString());
            CheckBox check = row.findViewById(R.id.checkMilestone);
            check.setChecked(milestone.completed);
            check.setOnCheckedChangeListener((button, checked) -> {
                long now = System.currentTimeMillis();
                MilestoneEntity update = milestone;
                update.completed = checked;
                update.completedAt = checked ? (update.completedAt > 0 ? update.completedAt : now) : 0;
                update.updatedAt = now;
                update.syncStatus = SyncActions.statusForUpdate(ownerId, update.syncStatus);
                executor.execute(() -> {
                    AppDatabase.get(this).milestoneDao().update(update);
                    ReminderScheduler.sync(this, ReminderRules.TYPE_MILESTONE, update.id,
                            update.ownerId, update.title, update.reminderAt, !checked);
                    runOnUiThread(this::load);
                });
            });
            row.findViewById(R.id.textMilestoneTitle).setOnClickListener(view ->
                    openMilestoneEditor(milestone.id));
            row.findViewById(R.id.buttonDeleteMilestone).setOnClickListener(view ->
                    confirmDeleteMilestone(milestone.id));
            milestonesContainer.addView(row);
        }
    }

    private void renderPlans(List<PlanEntity> plans) {
        plansContainer.removeAllViews();
        findViewById(R.id.textNoLinkedPlans).setVisibility(
                plans.isEmpty() ? View.VISIBLE : View.GONE);
        for (PlanEntity plan : plans) {
            View row = LayoutInflater.from(this).inflate(
                    R.layout.item_linked_plan, plansContainer, false);
            ((TextView) row.findViewById(R.id.textLinkedPlanTitle)).setText(plan.title
                    + "  |  " + getString(R.string.plan_percent, plan.percent));
            row.findViewById(R.id.buttonOpenLinkedPlan).setOnClickListener(view ->
                    openPlanDetail(plan.id));
            plansContainer.addView(row);
        }
    }

    private void renderNotes(List<NoteEntity> notes) {
        notesContainer.removeAllViews();
        findViewById(R.id.textNoLinkedNotes).setVisibility(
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
        findViewById(R.id.textNoLinkedTasks).setVisibility(
                tasks.isEmpty() ? View.VISIBLE : View.GONE);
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

    private void openGoalEditor() {
        Intent intent = new Intent(this, GoalEditorActivity.class);
        intent.putExtra(GoalEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(GoalEditorActivity.EXTRA_GOAL_ID, goalId);
        startActivity(intent);
    }

    private void openTargetEditor(String targetId, boolean focusProgress) {
        Intent intent = new Intent(this, TargetEditorActivity.class);
        intent.putExtra(TargetEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(TargetEditorActivity.EXTRA_GOAL_ID, goalId);
        if (targetId != null) {
            intent.putExtra(TargetEditorActivity.EXTRA_TARGET_ID, targetId);
            intent.putExtra("extra_focus_progress", focusProgress);
        }
        startActivity(intent);
    }

    private void openMilestoneEditor(String milestoneId) {
        Intent intent = new Intent(this, MilestoneEditorActivity.class);
        intent.putExtra(MilestoneEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(MilestoneEditorActivity.EXTRA_GOAL_ID, goalId);
        if (milestoneId != null) {
            intent.putExtra(MilestoneEditorActivity.EXTRA_MILESTONE_ID, milestoneId);
        }
        startActivity(intent);
    }

    private void openPlanEditor() {
        Intent intent = new Intent(this, PlanEditorActivity.class);
        intent.putExtra(PlanEditorActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(PlanEditorActivity.EXTRA_GOAL_ID, goalId);
        startActivity(intent);
    }

    private void openPlanDetail(String planId) {
        Intent intent = new Intent(this, PlanDetailActivity.class);
        intent.putExtra(PlanDetailActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(PlanDetailActivity.EXTRA_PLAN_ID, planId);
        startActivity(intent);
    }

    private void openNoteEditor(String noteId) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        intent.putExtra(NoteEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (noteId != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        } else {
            intent.putExtra(NoteEditorActivity.EXTRA_GOAL_ID, goalId);
        }
        startActivity(intent);
    }

    private void openTaskEditor(String taskId) {
        Intent intent = new Intent(this, TaskEditorActivity.class);
        intent.putExtra(TaskEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (taskId != null) {
            intent.putExtra(TaskEditorActivity.EXTRA_TASK_ID, taskId);
        } else {
            intent.putExtra(TaskEditorActivity.EXTRA_GOAL_ID, goalId);
        }
        startActivity(intent);
    }

    private void toggleArchive() {
        final boolean archived = !goal.archived;
        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            long now = System.currentTimeMillis();
            database.goalDao().setArchived(goalId, archived, now);
            GoalEntity updated = database.goalDao().getById(goalId);
            if (archived) {
                ReminderScheduler.cancel(this, ReminderRules.TYPE_GOAL, goalId);
            } else if (updated != null) {
                ReminderScheduler.sync(this, ReminderRules.TYPE_GOAL, updated.id,
                        updated.ownerId, updated.title, updated.reminderAt,
                        !GoalEntity.STATUS_COMPLETED.equals(updated.status));
            }
            for (MilestoneEntity milestone : database.milestoneDao().getForGoal(goalId)) {
                if (archived) {
                    ReminderScheduler.cancel(this, ReminderRules.TYPE_MILESTONE, milestone.id);
                } else {
                    ReminderScheduler.sync(this, ReminderRules.TYPE_MILESTONE, milestone.id,
                            milestone.ownerId, milestone.title, milestone.reminderAt,
                            !milestone.completed);
                }
            }
            for (PlanEntity plan : database.planDao().getForGoal(ownerId, goalId)) {
                if (archived) {
                    ReminderScheduler.cancel(this, ReminderRules.TYPE_PLAN, plan.id);
                } else {
                    ReminderScheduler.sync(this, ReminderRules.TYPE_PLAN, plan.id,
                            plan.ownerId, plan.title, plan.reminderAt, plan.completedAt <= 0);
                }
            }
            runOnUiThread(() -> {
                Toast.makeText(this, archived
                        ? R.string.goal_archived_message : R.string.goal_restored_message,
                        Toast.LENGTH_SHORT).show();
                load();
            });
        });
    }

    private void confirmDeleteGoal() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.goal_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.goal_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        long now = System.currentTimeMillis();
                        ReminderScheduler.cancel(this, ReminderRules.TYPE_GOAL, goalId);
                        for (MilestoneEntity milestone : database.milestoneDao().getForGoal(goalId)) {
                            ReminderScheduler.cancel(this,
                                    ReminderRules.TYPE_MILESTONE, milestone.id);
                        }
                        SyncActions.deleteGoalCascade(database, ownerId, goalId, now);
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.goal_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    });
                })
                .show();
    }

    private void confirmDeleteTarget(String targetId) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.target_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.target_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        AppDatabase database = AppDatabase.get(this);
                        long now = System.currentTimeMillis();
                        database.taskDao().clearTargetLinks(ownerId, targetId, now);
                        SyncActions.delete(database, SyncActions.TYPE_TARGET, targetId, now);
                        runOnUiThread(this::load);
                    });
                })
                .show();
    }

    private void confirmDeleteMilestone(String milestoneId) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.milestone_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.milestone_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        ReminderScheduler.cancel(this,
                                ReminderRules.TYPE_MILESTONE, milestoneId);
                        SyncActions.delete(AppDatabase.get(this), SyncActions.TYPE_MILESTONE,
                                milestoneId, System.currentTimeMillis());
                        runOnUiThread(this::load);
                    });
                })
                .show();
    }

    private static String format(double value) {
        return value == (long) value
                ? String.format(Locale.US, "%d", (long) value)
                : String.format(Locale.US, "%s", value);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
