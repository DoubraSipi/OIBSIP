package com.oibsip.todoapp;

import java.util.List;

/** Shared local-first write and deletion rules for all Room modules. */
final class SyncActions {

    static final String TYPE_TASK = "task";
    static final String TYPE_GOAL = "goal";
    static final String TYPE_TARGET = "target";
    static final String TYPE_MILESTONE = "milestone";
    static final String TYPE_PLAN = "plan";
    static final String TYPE_STEP = "step";
    static final String TYPE_NOTE = "note";

    private SyncActions() {
    }

    static String statusForUpdate(String ownerId, String currentStatus) {
        if (TaskEntity.OWNER_GUEST.equals(ownerId)) {
            return SyncState.LOCAL;
        }
        if (SyncState.PENDING_UPLOAD.equals(currentStatus)
                || SyncState.PENDING_DELETE.equals(currentStatus)) {
            return currentStatus;
        }
        return SyncState.PENDING_UPLOAD;
    }

    /** Marks synced records for cloud deletion; never-uploaded records can be removed directly. */
    static void delete(AppDatabase database, String type, String id, long now) {
        if (id == null) {
            return;
        }
        if (TYPE_TASK.equals(type)) {
            TaskEntity record = database.taskDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.taskDao().markPendingDelete(id, now);
            } else {
                database.taskDao().deleteById(id);
            }
        } else if (TYPE_GOAL.equals(type)) {
            GoalEntity record = database.goalDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.goalDao().markPendingDelete(id, now);
            } else {
                database.goalDao().deleteById(id);
            }
        } else if (TYPE_TARGET.equals(type)) {
            TargetEntity record = database.targetDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.targetDao().markPendingDelete(id, now);
            } else {
                database.targetDao().deleteById(id);
            }
        } else if (TYPE_MILESTONE.equals(type)) {
            MilestoneEntity record = database.milestoneDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.milestoneDao().markPendingDelete(id, now);
            } else {
                database.milestoneDao().deleteById(id);
            }
        } else if (TYPE_PLAN.equals(type)) {
            PlanEntity record = database.planDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.planDao().markPendingDelete(id, now);
            } else {
                database.planDao().deleteById(id);
            }
        } else if (TYPE_STEP.equals(type)) {
            PlanStepEntity record = database.planStepDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.planStepDao().markPendingDelete(id, now);
            } else {
                database.planStepDao().deleteById(id);
            }
        } else if (TYPE_NOTE.equals(type)) {
            NoteEntity record = database.noteDao().getById(id);
            if (record == null) {
                return;
            }
            if (SyncState.SYNCED.equals(record.syncStatus)) {
                database.noteDao().markPendingDelete(id, now);
            } else {
                database.noteDao().deleteById(id);
            }
        }
    }

    /** Clears references to a deleted goal before staging the goal and its owned children. */
    static void deleteGoalCascade(AppDatabase database, String ownerId, String goalId, long now) {
        database.taskDao().clearGoalLinks(ownerId, goalId, now);
        database.planDao().clearGoalLinks(ownerId, goalId, now);
        database.noteDao().clearGoalLinks(ownerId, goalId, now);
        List<TargetEntity> targets = database.targetDao().getForGoal(goalId);
        for (TargetEntity target : targets) {
            database.taskDao().clearTargetLinks(ownerId, target.id, now);
            delete(database, TYPE_TARGET, target.id, now);
        }
        List<MilestoneEntity> milestones = database.milestoneDao().getForGoal(goalId);
        for (MilestoneEntity milestone : milestones) {
            delete(database, TYPE_MILESTONE, milestone.id, now);
        }
        delete(database, TYPE_GOAL, goalId, now);
    }

    /** Clears references to a deleted plan before staging the plan and its steps. */
    static void deletePlanCascade(AppDatabase database, String ownerId, String planId, long now) {
        database.taskDao().clearPlanLinksForPlan(ownerId, planId, now);
        database.noteDao().clearPlanLinks(ownerId, planId, now);
        List<PlanStepEntity> steps = database.planStepDao().getForPlan(planId);
        for (PlanStepEntity step : steps) {
            if (step.taskId != null) {
                database.taskDao().clearPlanLink(step.taskId, now);
            }
            delete(database, TYPE_STEP, step.id, now);
        }
        delete(database, TYPE_PLAN, planId, now);
    }

    /** Counts pending writes for one owner only, so another account's cache cannot block sign-out. */
    static int pendingCount(AppDatabase database, String ownerId) {
        return database.taskDao().countPending(ownerId)
                + database.goalDao().countPending(ownerId)
                + database.targetDao().countPending(ownerId)
                + database.milestoneDao().countPending(ownerId)
                + database.planDao().countPending(ownerId)
                + database.planStepDao().countPending(ownerId)
                + database.noteDao().countPending(ownerId);
    }

    /** Removes every local record belonging to an account, including related module rows. */
    static void clearOwnerData(AppDatabase database, String uid) {
        database.taskDao().deleteOwnerTasks(uid);
        database.planStepDao().deleteOwnerPlanSteps(uid);
        database.planDao().deleteOwnerPlans(uid);
        database.milestoneDao().deleteOwnerMilestones(uid);
        database.targetDao().deleteOwnerTargets(uid);
        database.goalDao().deleteOwnerGoals(uid);
        database.noteDao().deleteOwnerNotes(uid);
        database.profileDao().deleteById(uid);
    }
}
