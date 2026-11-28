package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class InsightsCalculatorTest {

    private static long time(int month, int day, int hour) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(2026, month, day, hour, 0, 0);
        return calendar.getTimeInMillis();
    }

    private static TaskEntity task(String id, long dueDate, boolean completed, String status,
                                   long completedAt, long updatedAt) {
        TaskEntity task = new TaskEntity();
        task.id = id;
        task.dueDate = dueDate;
        task.completed = completed;
        task.status = status;
        task.completedAt = completedAt;
        task.updatedAt = updatedAt;
        return task;
    }

    private static GoalEntity goal(String id, String status, boolean archived) {
        GoalEntity goal = new GoalEntity();
        goal.id = id;
        goal.status = status;
        goal.archived = archived;
        return goal;
    }

    private static MilestoneEntity milestone(String id, String goalId, boolean completed,
                                             long dueDate) {
        MilestoneEntity milestone = new MilestoneEntity();
        milestone.id = id;
        milestone.goalId = goalId;
        milestone.completed = completed;
        milestone.dueDate = dueDate;
        return milestone;
    }

    private static PlanEntity plan(String id, boolean archived, long completedAt, long startDate) {
        PlanEntity plan = new PlanEntity();
        plan.id = id;
        plan.archived = archived;
        plan.completedAt = completedAt;
        plan.startDate = startDate;
        return plan;
    }

    private static PlanStepEntity step(String id, String planId, boolean completed) {
        PlanStepEntity step = new PlanStepEntity();
        step.id = id;
        step.planId = planId;
        step.completed = completed;
        return step;
    }

    private static InsightsData emptyCalculate(long now) {
        return InsightsCalculator.calculate(Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), now);
    }

    @Test
    public void emptyDataProducesSafeZerosAndSevenDayBuckets() {
        InsightsData data = emptyCalculate(time(Calendar.NOVEMBER, 27, 15));
        assertFalse(data.hasAnyData);
        assertEquals(0, data.totalTasks);
        assertEquals(0, data.completionRate);
        assertEquals(0, data.goalProgress);
        assertEquals(0, data.planCompletionRate);
        assertEquals(7, data.dailyCompletions.length);
        assertEquals(0, data.dailyCompletions[6]);
    }

    @Test
    public void taskSummaryCountsCompletionAndOverdueFromStoredFields() {
        long now = time(Calendar.NOVEMBER, 27, 15);
        List<TaskEntity> tasks = Arrays.asList(
                task("done", 0, true, TaskRules.STATUS_COMPLETED, now - 1000, now - 1000),
                task("late", time(Calendar.NOVEMBER, 26, 9), false,
                        TaskRules.STATUS_PENDING, 0, now),
                task("future", time(Calendar.DECEMBER, 1, 9), false,
                        TaskRules.STATUS_PENDING, 0, now),
                task("legacy", 0, false, TaskRules.STATUS_IN_PROGRESS, 0, now));

        InsightsData data = InsightsCalculator.calculate(tasks, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), now);
        assertTrue(data.hasAnyData);
        assertEquals(4, data.totalTasks);
        assertEquals(1, data.completedTasks);
        assertEquals(3, data.pendingTasks);
        assertEquals(1, data.overdueTasks);
        assertEquals(25, data.completionRate);
    }

    @Test
    public void goalSummaryAveragesVisibleGoalsAndCountsUpcomingMilestones() {
        long now = time(Calendar.NOVEMBER, 27, 15);
        List<GoalEntity> goals = Arrays.asList(
                goal("g1", GoalEntity.STATUS_IN_PROGRESS, false),
                goal("g2", GoalEntity.STATUS_COMPLETED, false),
                goal("g3", GoalEntity.STATUS_IN_PROGRESS, true));
        List<MilestoneEntity> milestones = Arrays.asList(
                milestone("m1", "g1", true, now - 1000),
                milestone("m2", "g1", false, now + 2 * 86400000L),
                milestone("m3", "g1", false, now + 30 * 86400000L),
                milestone("m4", "g3", false, now + 3 * 86400000L));

        InsightsData data = InsightsCalculator.calculate(Collections.emptyList(), goals,
                Collections.emptyList(), milestones, Collections.emptyList(),
                Collections.emptyList(), now);
        assertEquals(1, data.activeGoals);
        assertEquals(1, data.completedGoals);
        assertEquals(67, data.goalProgress);
        assertEquals(1, data.upcomingMilestones);
    }

    @Test
    public void planSummaryExcludesArchivedPlansFromRate() {
        long now = time(Calendar.NOVEMBER, 27, 15);
        List<PlanEntity> plans = Arrays.asList(
                plan("p1", false, 0, 0),
                plan("p2", false, now - 1000, 0),
                plan("p3", false, 0, now + 86400000L),
                plan("p4", true, now - 1000, 0));
        List<PlanStepEntity> steps = Arrays.asList(
                step("s1", "p1", true), step("s2", "p1", false), step("s3", "p2", true));

        InsightsData data = InsightsCalculator.calculate(Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                plans, steps, now);
        assertEquals(1, data.activePlans);
        assertEquals(1, data.completedPlans);
        assertEquals(33, data.planCompletionRate);
    }

    @Test
    public void trendsUseCompletionDateAndLegacyUpdatedAtFallback() {
        long now = time(Calendar.NOVEMBER, 27, 15);
        List<TaskEntity> tasks = Arrays.asList(
                task("today", 0, true, TaskRules.STATUS_COMPLETED,
                        time(Calendar.NOVEMBER, 27, 10), 0),
                task("yesterday", 0, true, TaskRules.STATUS_COMPLETED,
                        time(Calendar.NOVEMBER, 26, 10), 0),
                task("lastWeek", 0, true, TaskRules.STATUS_COMPLETED,
                        time(Calendar.NOVEMBER, 19, 10), 0),
                task("lastMonth", 0, true, TaskRules.STATUS_COMPLETED,
                        time(Calendar.OCTOBER, 20, 10), 0),
                task("legacy", 0, true, TaskRules.STATUS_COMPLETED,
                        0, time(Calendar.NOVEMBER, 25, 10)));

        InsightsData data = InsightsCalculator.calculate(tasks, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), now);
        assertEquals(1, data.dailyCompletions[6]);
        assertEquals(1, data.dailyCompletions[5]);
        assertEquals(3, data.weeklyCompleted);
        assertEquals(1, data.previousWeeklyCompleted);
        assertEquals(4, data.monthlyCompleted);
        assertEquals(1, data.previousMonthlyCompleted);
        assertEquals(time(Calendar.NOVEMBER, 25, 10), InsightsCalculator.completionTime(tasks.get(4)));
    }
}
