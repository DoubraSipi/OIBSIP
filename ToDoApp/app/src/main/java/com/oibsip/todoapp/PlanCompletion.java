package com.oibsip.todoapp;

import android.content.Context;

import java.util.List;

/** Keeps a plan's completion timestamp and reminder consistent with its actual steps. */
final class PlanCompletion {

    private PlanCompletion() {
    }

    static void sync(Context context, AppDatabase database, String planId, long now) {
        PlanEntity plan = database.planDao().getById(planId);
        if (plan == null) {
            return;
        }
        List<PlanStepEntity> steps = database.planStepDao().getForPlan(planId);
        boolean complete = PlanProgress.allStepsComplete(steps);
        long target = complete ? (plan.completedAt > 0 ? plan.completedAt : now) : 0;
        if (target != plan.completedAt) {
            database.planDao().setCompletedAt(planId, target, now);
            if (complete) {
                ReminderScheduler.cancel(context, ReminderRules.TYPE_PLAN, planId);
            } else {
                PlanEntity updated = database.planDao().getById(planId);
                if (updated != null) {
                    ReminderScheduler.sync(context, ReminderRules.TYPE_PLAN, updated.id,
                            updated.ownerId, updated.title, updated.reminderAt, true);
                }
            }
        }
    }
}
