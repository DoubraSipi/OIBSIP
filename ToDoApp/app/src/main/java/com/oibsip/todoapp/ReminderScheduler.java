package com.oibsip.todoapp;

import android.content.Context;

import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** Schedules and cancels reminders with one WorkManager job per record. */
public final class ReminderScheduler {

    static final String KEY_TYPE = "type";
    static final String KEY_ID = "id";
    static final String KEY_OWNER_ID = "ownerId";
    static final String KEY_TITLE = "title";
    static final String KEY_REMINDER_AT = "reminderAt";
    private static final String TAG = "eto-reminder";

    private ReminderScheduler() {
    }

    public static void sync(Context context, String type, String id, String ownerId,
                            String title, long reminderAt, boolean active) {
        if (!ReminderRules.isKnownType(type) || id == null) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean allowed = ReminderRules.shouldSchedule(reminderAt, now, active,
                ReminderPreferences.isEnabled(context),
                ReminderPreferences.isTypeEnabled(context, type),
                ReminderPreferences.hasPermission(context));
        if (!allowed) {
            cancel(context, type, id);
            return;
        }

        Data input = new Data.Builder()
                .putString(KEY_TYPE, type)
                .putString(KEY_ID, id)
                .putString(KEY_OWNER_ID, ownerId)
                .putString(KEY_TITLE, title == null ? "" : title)
                .putLong(KEY_REMINDER_AT, reminderAt)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInitialDelay(reminderAt - now, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag(TAG)
                .build();
        WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
                ReminderRules.workName(type, id), ExistingWorkPolicy.REPLACE, request);
    }

    public static void cancel(Context context, String type, String id) {
        if (!ReminderRules.isKnownType(type) || id == null) {
            return;
        }
        WorkManager.getInstance(context.getApplicationContext())
                .cancelUniqueWork(ReminderRules.workName(type, id));
    }

    /** Re-arms all future reminders after sign-in, app start or a preference change. */
    public static void rescheduleForOwner(Context context, String ownerId) {
        if (ownerId == null) {
            return;
        }
        AppDatabase database = AppDatabase.get(context.getApplicationContext());
        long now = System.currentTimeMillis();

        List<TaskEntity> tasks = database.taskDao().getPendingReminders(ownerId, now);
        for (TaskEntity task : tasks) {
            if (!TaskRules.isCompleted(task)) {
                sync(context, ReminderRules.TYPE_TASK, task.id, task.ownerId,
                        task.title, task.reminderAt, true);
            }
        }
        List<GoalEntity> goals = database.goalDao().getPendingReminders(ownerId, now);
        for (GoalEntity goal : goals) {
            if (!GoalEntity.STATUS_COMPLETED.equals(goal.status)) {
                sync(context, ReminderRules.TYPE_GOAL, goal.id, goal.ownerId,
                        goal.title, goal.reminderAt, true);
            }
        }
        List<MilestoneEntity> milestones = database.milestoneDao().getPendingReminders(ownerId, now);
        for (MilestoneEntity milestone : milestones) {
            if (!milestone.completed) {
                sync(context, ReminderRules.TYPE_MILESTONE, milestone.id, milestone.ownerId,
                        milestone.title, milestone.reminderAt, true);
            }
        }
        List<PlanEntity> plans = database.planDao().getPendingReminders(ownerId, now);
        for (PlanEntity plan : plans) {
            if (plan.completedAt <= 0) {
                sync(context, ReminderRules.TYPE_PLAN, plan.id, plan.ownerId,
                        plan.title, plan.reminderAt, true);
            }
        }
    }

    /** Drops queued reminders when notifications are disabled or an owner signs out. */
    public static void cancelAllForOwner(Context context, String ownerId) {
        if (ownerId == null) {
            return;
        }
        AppDatabase database = AppDatabase.get(context.getApplicationContext());
        for (TaskEntity task : database.taskDao().getTasks(ownerId)) {
            cancel(context, ReminderRules.TYPE_TASK, task.id);
        }
        for (GoalEntity goal : database.goalDao().getAllGoals(ownerId)) {
            cancel(context, ReminderRules.TYPE_GOAL, goal.id);
        }
        for (MilestoneEntity milestone : database.milestoneDao().getForOwner(ownerId)) {
            cancel(context, ReminderRules.TYPE_MILESTONE, milestone.id);
        }
        for (PlanEntity plan : database.planDao().getAll(ownerId)) {
            cancel(context, ReminderRules.TYPE_PLAN, plan.id);
        }
    }
}
