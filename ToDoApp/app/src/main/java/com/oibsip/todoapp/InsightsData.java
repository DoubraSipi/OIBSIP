package com.oibsip.todoapp;

/** Immutable snapshot of the metrics displayed by the Insights section. */
final class InsightsData {

    final int totalTasks;
    final int completedTasks;
    final int pendingTasks;
    final int overdueTasks;
    final int completionRate;

    final int activeGoals;
    final int completedGoals;
    final int goalProgress;
    final int upcomingMilestones;

    final int activePlans;
    final int completedPlans;
    final int planCompletionRate;

    final int[] dailyCompletions;
    final String[] dailyLabels;
    final int weeklyCompleted;
    final int previousWeeklyCompleted;
    final int monthlyCompleted;
    final int previousMonthlyCompleted;
    final boolean hasAnyData;

    InsightsData(int totalTasks, int completedTasks, int pendingTasks, int overdueTasks,
                 int completionRate, int activeGoals, int completedGoals, int goalProgress,
                 int upcomingMilestones, int activePlans, int completedPlans,
                 int planCompletionRate, int[] dailyCompletions, String[] dailyLabels,
                 int weeklyCompleted, int previousWeeklyCompleted, int monthlyCompleted,
                 int previousMonthlyCompleted, boolean hasAnyData) {
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.pendingTasks = pendingTasks;
        this.overdueTasks = overdueTasks;
        this.completionRate = completionRate;
        this.activeGoals = activeGoals;
        this.completedGoals = completedGoals;
        this.goalProgress = goalProgress;
        this.upcomingMilestones = upcomingMilestones;
        this.activePlans = activePlans;
        this.completedPlans = completedPlans;
        this.planCompletionRate = planCompletionRate;
        this.dailyCompletions = dailyCompletions;
        this.dailyLabels = dailyLabels;
        this.weeklyCompleted = weeklyCompleted;
        this.previousWeeklyCompleted = previousWeeklyCompleted;
        this.monthlyCompleted = monthlyCompleted;
        this.previousMonthlyCompleted = previousMonthlyCompleted;
        this.hasAnyData = hasAnyData;
    }
}
