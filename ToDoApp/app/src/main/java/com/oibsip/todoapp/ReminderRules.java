package com.oibsip.todoapp;

/** Pure rules for deciding whether a reminder should be scheduled or shown. */
final class ReminderRules {

    static final String TYPE_TASK = "task";
    static final String TYPE_GOAL = "goal";
    static final String TYPE_MILESTONE = "milestone";
    static final String TYPE_PLAN = "plan";

    private ReminderRules() {
    }

    static boolean isKnownType(String type) {
        return TYPE_TASK.equals(type) || TYPE_GOAL.equals(type)
                || TYPE_MILESTONE.equals(type) || TYPE_PLAN.equals(type);
    }

    /**
     * A reminder is scheduled only when its time is still in the future, the record is active,
     * the user enabled both the master switch and this category, and notifications are allowed.
     */
    static boolean shouldSchedule(long reminderAt, long now, boolean active,
                                  boolean masterEnabled, boolean categoryEnabled,
                                  boolean permissionGranted) {
        return reminderAt > now && active && masterEnabled && categoryEnabled && permissionGranted;
    }

    /** Stable unique work name; WorkManager REPLACE guarantees one job per record. */
    static String workName(String type, String recordId) {
        return "eto-reminder-" + type + "-" + recordId;
    }

    /** Stable positive notification id so a repeated reminder updates rather than duplicates. */
    static int notificationId(String type, String recordId) {
        return (type + ":" + recordId).hashCode() & 0x7fffffff;
    }
}
