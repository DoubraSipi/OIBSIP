package com.oibsip.todoapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

/** Shows a reminder notification only while the record is still active and permitted. */
public class ReminderWorker extends Worker {

    private static final String CHANNEL_ID = "eto_reminders";

    public ReminderWorker(Context context, WorkerParameters parameters) {
        super(context, parameters);
    }

    @Override
    public Result doWork() {
        String type = getInputData().getString(ReminderScheduler.KEY_TYPE);
        String id = getInputData().getString(ReminderScheduler.KEY_ID);
        String ownerId = getInputData().getString(ReminderScheduler.KEY_OWNER_ID);
        String title = getInputData().getString(ReminderScheduler.KEY_TITLE);
        long reminderAt = getInputData().getLong(ReminderScheduler.KEY_REMINDER_AT, 0L);

        if (!ReminderRules.isKnownType(type) || id == null
                || !ReminderPreferences.isEnabled(getApplicationContext())
                || !ReminderPreferences.isTypeEnabled(getApplicationContext(), type)
                || !ReminderPreferences.hasPermission(getApplicationContext())
                || !stillValid(type, id, ownerId, reminderAt)) {
            return Result.success();
        }

        createChannel();
        int notificationId = ReminderRules.notificationId(type, id);
        Intent intent = new Intent(getApplicationContext(), DashboardActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                getApplicationContext(), notificationId, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getApplicationContext()
                        .getString(R.string.notification_reminder_title))
                .setContentText(title == null || title.isEmpty()
                        ? getApplicationContext().getString(R.string.notification_reminder_body)
                        : title)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build();
        NotificationManagerCompat.from(getApplicationContext()).notify(notificationId, notification);
        return Result.success();
    }

    private boolean stillValid(String type, String id, String ownerId, long reminderAt) {
        AppDatabase database = AppDatabase.get(getApplicationContext());
        if (ReminderRules.TYPE_TASK.equals(type)) {
            TaskEntity task = database.taskDao().getById(id);
            return task != null && ownerId.equals(task.ownerId)
                    && task.reminderAt == reminderAt && !TaskRules.isCompleted(task)
                    && !TaskEntity.STATUS_PENDING_DELETE.equals(task.syncStatus);
        }
        if (ReminderRules.TYPE_GOAL.equals(type)) {
            GoalEntity goal = database.goalDao().getById(id);
            return goal != null && ownerId.equals(goal.ownerId) && !goal.archived
                    && goal.reminderAt == reminderAt
                    && !GoalEntity.STATUS_COMPLETED.equals(goal.status)
                    && !SyncState.PENDING_DELETE.equals(goal.syncStatus);
        }
        if (ReminderRules.TYPE_MILESTONE.equals(type)) {
            MilestoneEntity milestone = database.milestoneDao().getById(id);
            return milestone != null && ownerId.equals(milestone.ownerId)
                    && milestone.reminderAt == reminderAt && !milestone.completed
                    && !SyncState.PENDING_DELETE.equals(milestone.syncStatus);
        }
        if (ReminderRules.TYPE_PLAN.equals(type)) {
            PlanEntity plan = database.planDao().getById(id);
            return plan != null && ownerId.equals(plan.ownerId) && !plan.archived
                    && plan.reminderAt == reminderAt && plan.completedAt <= 0
                    && !SyncState.PENDING_DELETE.equals(plan.syncStatus);
        }
        return false;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) getApplicationContext().getSystemService(
                        Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getApplicationContext().getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        manager.createNotificationChannel(channel);
    }
}
