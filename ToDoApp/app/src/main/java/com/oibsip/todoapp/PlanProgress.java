package com.oibsip.todoapp;

import java.util.List;

/**
 * Deterministic plan progress and status rules:
 * - Progress is completed steps / total steps.
 * - A plan is complete only when it has at least one step and every step is completed.
 * - Upcoming means it has a future start date and is not complete.
 * - Active means it is neither upcoming nor complete.
 * - Archived plans never appear in active/upcoming/completed views.
 */
final class PlanProgress {

    private PlanProgress() {
    }

    static boolean allStepsComplete(List<PlanStepEntity> steps) {
        if (steps == null || steps.isEmpty()) {
            return false;
        }
        for (PlanStepEntity step : steps) {
            if (step == null || !step.completed) {
                return false;
            }
        }
        return true;
    }

    static int percent(PlanEntity plan, List<PlanStepEntity> steps) {
        if (plan == null) {
            return 0;
        }
        if (allStepsComplete(steps)) {
            return 100;
        }
        if (steps == null || steps.isEmpty()) {
            return 0;
        }
        int done = 0;
        for (PlanStepEntity step : steps) {
            if (step != null && step.completed) {
                done++;
            }
        }
        return Math.round((float) done / steps.size() * 100);
    }

    static boolean isUpcoming(PlanEntity plan, long now) {
        return plan != null && !plan.archived && plan.completedAt <= 0 && plan.startDate > now;
    }

    static boolean isCompleted(PlanEntity plan) {
        return plan != null && !plan.archived && plan.completedAt > 0;
    }

    static boolean isActive(PlanEntity plan, long now) {
        return plan != null && !plan.archived && !isUpcoming(plan, now) && !isCompleted(plan);
    }
}
