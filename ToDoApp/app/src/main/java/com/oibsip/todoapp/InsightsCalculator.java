package com.oibsip.todoapp;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure analytics helpers. All values come from the supplied Room records; no sample data is
 * generated. Metric definitions are documented on the Insights screen.
 */
final class InsightsCalculator {

    private static final long WEEK_MS = 7L * 24 * 60 * 60 * 1000;

    private InsightsCalculator() {
    }

    static InsightsData calculate(List<TaskEntity> tasks, List<GoalEntity> goals,
                                  List<TargetEntity> targets, List<MilestoneEntity> milestones,
                                  List<PlanEntity> plans, List<PlanStepEntity> steps, long now) {
        List<TaskEntity> safeTasks = tasks == null ? new ArrayList<>() : tasks;
        List<GoalEntity> safeGoals = goals == null ? new ArrayList<>() : goals;
        List<PlanEntity> safePlans = plans == null ? new ArrayList<>() : plans;

        int completedTasks = 0;
        int overdueTasks = 0;
        for (TaskEntity task : safeTasks) {
            if (TaskRules.isCompleted(task)) {
                completedTasks++;
            }
            if (TaskRules.isOverdue(task, now)) {
                overdueTasks++;
            }
        }
        int totalTasks = safeTasks.size();
        int completionRate = percent(completedTasks, totalTasks);

        Map<String, List<TargetEntity>> targetsByGoal = new HashMap<>();
        for (TargetEntity target : targets == null ? new ArrayList<TargetEntity>() : targets) {
            if (target != null) {
                targetsByGoal.computeIfAbsent(target.goalId, key -> new ArrayList<>()).add(target);
            }
        }
        Map<String, List<MilestoneEntity>> milestonesByGoal = new HashMap<>();
        for (MilestoneEntity milestone : milestones == null
                ? new ArrayList<MilestoneEntity>() : milestones) {
            if (milestone != null) {
                milestonesByGoal.computeIfAbsent(milestone.goalId, key -> new ArrayList<>())
                        .add(milestone);
            }
        }
        int activeGoals = 0;
        int completedGoals = 0;
        int progressSum = 0;
        int visibleGoals = 0;
        Set<String> visibleGoalIds = new HashSet<>();
        for (GoalEntity goal : safeGoals) {
            if (goal == null || goal.archived) {
                continue;
            }
            visibleGoals++;
            visibleGoalIds.add(goal.id);
            progressSum += GoalProgress.percent(goal,
                    targetsByGoal.get(goal.id), milestonesByGoal.get(goal.id));
            if (GoalEntity.STATUS_COMPLETED.equals(goal.status)) {
                completedGoals++;
            } else {
                activeGoals++;
            }
        }
        int goalProgress = visibleGoals == 0 ? 0 : (int) Math.round((double) progressSum / visibleGoals);

        int upcomingMilestones = 0;
        for (MilestoneEntity milestone : milestones == null
                ? new ArrayList<MilestoneEntity>() : milestones) {
            if (milestone != null && !milestone.completed
                    && visibleGoalIds.contains(milestone.goalId)
                    && milestone.dueDate > now && milestone.dueDate <= now + WEEK_MS) {
                upcomingMilestones++;
            }
        }

        Map<String, List<PlanStepEntity>> stepsByPlan = new HashMap<>();
        for (PlanStepEntity step : steps == null ? new ArrayList<PlanStepEntity>() : steps) {
            if (step != null) {
                stepsByPlan.computeIfAbsent(step.planId, key -> new ArrayList<>()).add(step);
            }
        }
        int activePlans = 0;
        int completedPlans = 0;
        int visiblePlans = 0;
        for (PlanEntity plan : safePlans) {
            if (plan == null || plan.archived) {
                continue;
            }
            visiblePlans++;
            if (PlanProgress.isCompleted(plan)) {
                completedPlans++;
            } else if (PlanProgress.isActive(plan, now)) {
                activePlans++;
            }
        }
        int planCompletionRate = percent(completedPlans, visiblePlans);

        int[] daily = dailyCompletions(safeTasks, now);
        String[] labels = dayLabels(now);
        long weekStart = startOfCurrentWeek(now);
        int[] week = periodCompletions(safeTasks, weekStart, now + 1);
        int[] previousWeek = periodCompletions(safeTasks, shiftDays(weekStart, -7), weekStart);
        int[] month = periodCompletions(safeTasks, startOfCurrentMonth(now), now + 1);
        int[] previousMonth = periodCompletions(safeTasks,
                startOfPreviousMonth(now), startOfCurrentMonth(now));

        boolean hasAnyData = totalTasks > 0 || !safeGoals.isEmpty() || !safePlans.isEmpty();
        return new InsightsData(totalTasks, completedTasks, totalTasks - completedTasks,
                overdueTasks, completionRate, activeGoals, completedGoals, goalProgress,
                upcomingMilestones, activePlans, completedPlans, planCompletionRate,
                daily, labels, week[0], previousWeek[0], month[0], previousMonth[0], hasAnyData);
    }

    static long completionTime(TaskEntity task) {
        if (!TaskRules.isCompleted(task)) {
            return 0;
        }
        return task.completedAt > 0 ? task.completedAt : task.updatedAt;
    }

    private static int percent(int part, int total) {
        return total == 0 ? 0 : (int) Math.round((double) part * 100 / total);
    }

    private static int[] dailyCompletions(List<TaskEntity> tasks, long now) {
        int[] values = new int[7];
        long todayStart = DateRanges.startOfDay(now);
        long[] starts = new long[7];
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(todayStart);
        for (int i = 6; i >= 0; i--) {
            starts[i] = calendar.getTimeInMillis();
            calendar.add(Calendar.DAY_OF_YEAR, -1);
        }
        for (TaskEntity task : tasks) {
            long time = completionTime(task);
            if (time <= 0 || time > now) {
                continue;
            }
            for (int i = 0; i < starts.length; i++) {
                long end = i == starts.length - 1 ? now + 1 : starts[i + 1];
                if (time >= starts[i] && time < end) {
                    values[i]++;
                    break;
                }
            }
        }
        return values;
    }

    private static String[] dayLabels(long now) {
        SimpleDateFormat format = new SimpleDateFormat("EEE", Locale.getDefault());
        String[] labels = new String[7];
        long todayStart = DateRanges.startOfDay(now);
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(todayStart);
        for (int i = 6; i >= 0; i--) {
            labels[i] = format.format(new Date(calendar.getTimeInMillis()));
            calendar.add(Calendar.DAY_OF_YEAR, -1);
        }
        return labels;
    }

    /** Returns one count in the requested [start, end) window. */
    private static int[] periodCompletions(List<TaskEntity> tasks, long start, long end) {
        int count = 0;
        for (TaskEntity task : tasks) {
            long time = completionTime(task);
            if (time >= start && time < end) {
                count++;
            }
        }
        return new int[]{count};
    }

    private static long shiftDays(long timestamp, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        calendar.add(Calendar.DAY_OF_YEAR, days);
        return calendar.getTimeInMillis();
    }

    private static long startOfCurrentWeek(long now) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(DateRanges.startOfDay(now));
        int offset = (calendar.get(Calendar.DAY_OF_WEEK) - calendar.getFirstDayOfWeek() + 7) % 7;
        calendar.add(Calendar.DAY_OF_YEAR, -offset);
        return calendar.getTimeInMillis();
    }

    private static long startOfCurrentMonth(long now) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(DateRanges.startOfDay(now));
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        return calendar.getTimeInMillis();
    }

    private static long startOfPreviousMonth(long now) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(startOfCurrentMonth(now));
        calendar.add(Calendar.MONTH, -1);
        return calendar.getTimeInMillis();
    }
}
