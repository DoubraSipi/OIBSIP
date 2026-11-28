package com.oibsip.todoapp;

/** Deterministic task priority, status and filter rules shared by UI and tests. */
final class TaskRules {

    static final int PRIORITY_LOW = 0;
    static final int PRIORITY_MEDIUM = 1;
    static final int PRIORITY_HIGH = 2;
    static final int PRIORITY_URGENT = 3;

    static final String STATUS_PENDING = "PENDING";
    static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    static final String STATUS_COMPLETED = "COMPLETED";

    static final String FILTER_ALL = "all";
    static final String FILTER_TODAY = "today";
    static final String FILTER_UPCOMING = "upcoming";
    static final String FILTER_OVERDUE = "overdue";
    static final String FILTER_COMPLETED = "completed";

    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private TaskRules() {
    }

    static int clampPriority(int priority) {
        if (priority < PRIORITY_LOW) {
            return PRIORITY_LOW;
        }
        return priority > PRIORITY_URGENT ? PRIORITY_URGENT : priority;
    }

    static String normalizeStatus(String status) {
        if (STATUS_IN_PROGRESS.equals(status) || STATUS_COMPLETED.equals(status)) {
            return status;
        }
        return STATUS_PENDING;
    }

    static int statusIndex(String status) {
        if (STATUS_IN_PROGRESS.equals(normalizeStatus(status))) {
            return 1;
        }
        if (STATUS_COMPLETED.equals(normalizeStatus(status))) {
            return 2;
        }
        return 0;
    }

    static String statusValue(int index) {
        switch (index) {
            case 1:
                return STATUS_IN_PROGRESS;
            case 2:
                return STATUS_COMPLETED;
            default:
                return STATUS_PENDING;
        }
    }

    static boolean isCompleted(TaskEntity task) {
        return task != null && (task.completed || STATUS_COMPLETED.equals(task.status));
    }

    /** Reconciles the boolean and string status fields without changing timestamps. */
    static void normalize(TaskEntity task) {
        if (task == null) {
            return;
        }
        boolean done = isCompleted(task);
        task.completed = done;
        task.status = done ? STATUS_COMPLETED : normalizeStatus(task.status);
    }

    /**
     * Applies a completion change consistently: the status, boolean flag, timestamp and
     * update time always move together. Reopening a completed task returns it to PENDING.
     */
    static void applyCompletion(TaskEntity task, boolean done, long now) {
        if (task == null) {
            return;
        }
        boolean wasDone = isCompleted(task);
        if (done) {
            task.completed = true;
            task.status = STATUS_COMPLETED;
            if (task.completedAt <= 0) {
                task.completedAt = now;
            }
        } else {
            task.completed = false;
            // Reopening a finished task returns to Pending; an In Progress task stays In Progress.
            task.status = wasDone ? STATUS_PENDING : normalizeStatus(task.status);
            task.completedAt = 0;
        }
        task.updatedAt = now;
    }

    static boolean isToday(TaskEntity task, long now) {
        return task != null && !isCompleted(task) && task.dueDate > 0 && !isOverdue(task, now)
                && DateRanges.isToday(task.dueDate, now);
    }

    static boolean isOverdue(TaskEntity task, long now) {
        return task != null && DateRanges.isOverdue(task.dueDate, isCompleted(task), now);
    }

    static boolean isUpcoming(TaskEntity task, long now) {
        return task != null && !isCompleted(task) && task.dueDate > 0
                && task.dueDate >= DateRanges.startOfDay(now) + DAY_MS;
    }

    /** All/Today/Upcoming/Overdue/Completed. Overdue takes precedence over Today. */
    static boolean matchesFilter(String filter, TaskEntity task, long now) {
        if (FILTER_TODAY.equals(filter)) {
            return isToday(task, now);
        }
        if (FILTER_UPCOMING.equals(filter)) {
            return isUpcoming(task, now);
        }
        if (FILTER_OVERDUE.equals(filter)) {
            return isOverdue(task, now);
        }
        if (FILTER_COMPLETED.equals(filter)) {
            return isCompleted(task);
        }
        return task != null;
    }
}
