package com.oibsip.todoapp;

import java.util.List;

/**
 * Deterministic goal progress calculation:
 * - A goal marked Completed is always 100%.
 * - Target progress is the average of each target's capped current/target ratio.
 * - Milestone progress is completed / total.
 * - When both exist, the two averages are weighted equally.
 * - A goal with neither targets nor milestones is 0% until completed.
 */
final class GoalProgress {

    private GoalProgress() {
    }

    static int percent(GoalEntity goal, List<TargetEntity> targets, List<MilestoneEntity> milestones) {
        if (goal == null) {
            return 0;
        }
        if (GoalEntity.STATUS_COMPLETED.equals(goal.status)) {
            return 100;
        }

        boolean hasTargets = targets != null && !targets.isEmpty();
        boolean hasMilestones = milestones != null && !milestones.isEmpty();
        if (!hasTargets && !hasMilestones) {
            return 0;
        }

        double targetSum = 0;
        if (hasTargets) {
            for (TargetEntity target : targets) {
                if (target == null) {
                    continue;
                }
                if (target.completed) {
                    targetSum += 1;
                } else if (target.targetValue > 0) {
                    targetSum += Math.min(1, Math.max(0, target.currentValue / target.targetValue));
                }
            }
            targetSum /= targets.size();
        }

        double milestoneSum = 0;
        if (hasMilestones) {
            int done = 0;
            for (MilestoneEntity milestone : milestones) {
                if (milestone != null && milestone.completed) {
                    done++;
                }
            }
            milestoneSum = (double) done / milestones.size();
        }

        double combined = hasTargets && hasMilestones
                ? (targetSum + milestoneSum) / 2
                : (hasTargets ? targetSum : milestoneSum);
        return Math.max(0, Math.min(100, (int) Math.round(combined * 100)));
    }
}
