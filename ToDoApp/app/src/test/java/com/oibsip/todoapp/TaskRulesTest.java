package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TaskRulesTest {

    private static long time(int day, int hour) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, Calendar.NOVEMBER, day, hour, 0, 0);
        return calendar.getTimeInMillis();
    }

    private static TaskEntity task(long dueDate, boolean completed, String status) {
        TaskEntity task = new TaskEntity();
        task.dueDate = dueDate;
        task.completed = completed;
        task.status = status;
        return task;
    }

    @Test
    public void priorityIsClampedToFourLevels() {
        assertEquals(TaskRules.PRIORITY_LOW, TaskRules.clampPriority(-4));
        assertEquals(TaskRules.PRIORITY_MEDIUM, TaskRules.clampPriority(1));
        assertEquals(TaskRules.PRIORITY_HIGH, TaskRules.clampPriority(2));
        assertEquals(TaskRules.PRIORITY_URGENT, TaskRules.clampPriority(3));
        assertEquals(TaskRules.PRIORITY_URGENT, TaskRules.clampPriority(99));
    }

    @Test
    public void statusValuesAndIndexesRoundTrip() {
        assertEquals(TaskRules.STATUS_PENDING, TaskRules.normalizeStatus(null));
        assertEquals(TaskRules.STATUS_PENDING, TaskRules.normalizeStatus("UNKNOWN"));
        for (int index = 0; index <= 2; index++) {
            assertEquals(index, TaskRules.statusIndex(TaskRules.statusValue(index)));
        }
        assertEquals(TaskRules.STATUS_IN_PROGRESS, TaskRules.statusValue(1));
        assertEquals(2, TaskRules.statusIndex(TaskRules.STATUS_COMPLETED));
    }

    @Test
    public void completionSetsStatusAndKeepsFirstCompletionTimestamp() {
        TaskEntity task = task(0, false, TaskRules.STATUS_IN_PROGRESS);
        TaskRules.applyCompletion(task, true, 5000L);
        assertTrue(task.completed);
        assertEquals(TaskRules.STATUS_COMPLETED, task.status);
        assertEquals(5000L, task.completedAt);
        assertEquals(5000L, task.updatedAt);

        TaskRules.applyCompletion(task, true, 9000L);
        assertEquals(5000L, task.completedAt);
        assertEquals(9000L, task.updatedAt);
    }

    @Test
    public void reopeningClearsCompletionAndReturnsToPending() {
        TaskEntity task = task(0, true, TaskRules.STATUS_COMPLETED);
        task.completedAt = 4000L;
        TaskRules.applyCompletion(task, false, 8000L);
        assertFalse(task.completed);
        assertEquals(TaskRules.STATUS_PENDING, task.status);
        assertEquals(0L, task.completedAt);
        assertEquals(8000L, task.updatedAt);
    }

    @Test
    public void savingInProgressTaskDoesNotResetItsStatus() {
        TaskEntity task = task(0, false, TaskRules.STATUS_IN_PROGRESS);
        task.completed = false;
        task.status = TaskRules.statusValue(1);
        TaskRules.applyCompletion(task, false, 8000L);
        assertEquals(TaskRules.STATUS_IN_PROGRESS, task.status);
        assertFalse(task.completed);
    }

    @Test
    public void normalizeReconcilesLegacyFlagAndStatus() {
        TaskEntity completedFlagOnly = task(0, true, null);
        TaskRules.normalize(completedFlagOnly);
        assertTrue(completedFlagOnly.completed);
        assertEquals(TaskRules.STATUS_COMPLETED, completedFlagOnly.status);

        TaskEntity completedStatusOnly = task(0, false, TaskRules.STATUS_COMPLETED);
        TaskRules.normalize(completedStatusOnly);
        assertTrue(completedStatusOnly.completed);
    }

    @Test
    public void allIncludesIndependentAndCompletedTasks() {
        long now = time(26, 15);
        TaskEntity independent = task(0, false, TaskRules.STATUS_PENDING);
        TaskEntity done = task(time(20, 10), true, TaskRules.STATUS_COMPLETED);
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_ALL, independent, now));
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_ALL, done, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_ALL, null, now));
    }

    @Test
    public void todayUpcomingAndOverdueAreDistinct() {
        long now = time(26, 15);
        TaskEntity overdue = task(time(25, 10), false, TaskRules.STATUS_PENDING);
        TaskEntity earlierToday = task(time(26, 9), false, TaskRules.STATUS_PENDING);
        TaskEntity laterToday = task(time(26, 18), false, TaskRules.STATUS_PENDING);
        TaskEntity upcoming = task(time(27, 8), false, TaskRules.STATUS_PENDING);
        TaskEntity noDueDate = task(0, false, TaskRules.STATUS_PENDING);

        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_OVERDUE, overdue, now));
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_OVERDUE, earlierToday, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_TODAY, earlierToday, now));
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_TODAY, laterToday, now));
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_UPCOMING, upcoming, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_UPCOMING, noDueDate, now));
    }

    @Test
    public void completedTasksAreExcludedFromDateFilters() {
        long now = time(26, 15);
        TaskEntity doneToday = task(time(26, 9), true, TaskRules.STATUS_COMPLETED);
        TaskEntity doneFuture = task(time(27, 9), true, TaskRules.STATUS_COMPLETED);

        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_COMPLETED, doneToday, now));
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_COMPLETED, doneFuture, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_TODAY, doneToday, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_OVERDUE, doneToday, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_UPCOMING, doneFuture, now));
    }

    @Test
    public void statusOnlyCompletionIsRecognisedByFilters() {
        TaskEntity task = task(time(25, 9), false, TaskRules.STATUS_COMPLETED);
        long now = time(26, 15);
        assertTrue(TaskRules.matchesFilter(TaskRules.FILTER_COMPLETED, task, now));
        assertFalse(TaskRules.matchesFilter(TaskRules.FILTER_OVERDUE, task, now));
    }

    @Test
    public void completionNeverDetachesGoalTargetPlanOrStepRelationships() {
        TaskEntity task = task(0, false, TaskRules.STATUS_IN_PROGRESS);
        task.goalId = "goal-1";
        task.targetId = "target-1";
        task.planId = "plan-1";
        task.planStepId = "step-1";

        TaskRules.applyCompletion(task, true, 5000L);
        TaskRules.applyCompletion(task, false, 9000L);

        assertEquals("goal-1", task.goalId);
        assertEquals("target-1", task.targetId);
        assertEquals("plan-1", task.planId);
        assertEquals("step-1", task.planStepId);
    }
}
