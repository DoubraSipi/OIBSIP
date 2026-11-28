package com.oibsip.todoapp;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

/** User-controlled notification preferences. */
public final class ReminderPreferences {

    private static final String FILE = "eto_preferences";
    public static final String KEY_MASTER = "reminders_enabled";
    public static final String KEY_TASKS = "reminder_tasks";
    public static final String KEY_GOALS = "reminder_goals";
    public static final String KEY_MILESTONES = "reminder_milestones";
    public static final String KEY_PLANS = "reminder_plans";
    public static final int PERMISSION_REQUEST_CODE = 731;

    private ReminderPreferences() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static boolean read(Context context, String key, boolean fallback) {
        return prefs(context).getBoolean(key, fallback);
    }

    static void write(Context context, String key, boolean value) {
        prefs(context).edit().putBoolean(key, value).apply();
    }

    static boolean isEnabled(Context context) {
        return read(context, KEY_MASTER, true);
    }

    static boolean isTypeEnabled(Context context, String type) {
        if (ReminderRules.TYPE_TASK.equals(type)) {
            return read(context, KEY_TASKS, true);
        }
        if (ReminderRules.TYPE_GOAL.equals(type)) {
            return read(context, KEY_GOALS, true);
        }
        if (ReminderRules.TYPE_MILESTONE.equals(type)) {
            return read(context, KEY_MILESTONES, true);
        }
        if (ReminderRules.TYPE_PLAN.equals(type)) {
            return read(context, KEY_PLANS, true);
        }
        return false;
    }

    static boolean hasPermission(Context context) {
        boolean enabledBySystem = NotificationManagerCompat.from(context).areNotificationsEnabled();
        if (Build.VERSION.SDK_INT < 33) {
            return enabledBySystem;
        }
        return enabledBySystem && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    static void requestPermission(Activity activity) {
        if (Build.VERSION.SDK_INT >= 33 && !hasPermission(activity)) {
            ActivityCompat.requestPermissions(activity,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    PERMISSION_REQUEST_CODE);
        }
    }
}
