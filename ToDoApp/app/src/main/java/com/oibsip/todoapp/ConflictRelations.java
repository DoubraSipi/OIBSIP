package com.oibsip.todoapp;

import java.util.Map;

/**
 * Pure helpers for conflict copies. A conflict copy receives a new primary key, so every local
 * relationship that pointed at the original record must be redirected to the copy. Mappings are
 * namespaced by record type because UUIDs are unique in practice but are not typed in the schema.
 */
final class ConflictRelations {

    private ConflictRelations() {
    }

    static String key(String type, String id) {
        return type + ":" + id;
    }

    static String map(Map<String, String> mappings, String type, String id) {
        if (id == null || id.isEmpty() || mappings == null) {
            return id;
        }
        String mapped = mappings.get(key(type, id));
        return mapped == null ? id : mapped;
    }

    static void remember(Map<String, String> mappings, String type, String originalId,
                         String copyId) {
        if (mappings != null && originalId != null && copyId != null) {
            mappings.put(key(type, originalId), copyId);
        }
    }

    /**
     * Only cloud-owned records may be replaced or follow a conflict-copy parent. Locally pending
     * descendants stay with the pending local parent and are never redirected.
     */
    static boolean isCloudOwned(String status) {
        return SyncState.SYNCED.equals(status);
    }

    static TaskEntity remapTask(TaskEntity task, Map<String, String> mappings) {
        if (task == null) {
            return null;
        }
        task.goalId = map(mappings, SyncActions.TYPE_GOAL, task.goalId);
        task.targetId = map(mappings, SyncActions.TYPE_TARGET, task.targetId);
        task.planId = map(mappings, SyncActions.TYPE_PLAN, task.planId);
        task.planStepId = map(mappings, SyncActions.TYPE_STEP, task.planStepId);
        return task;
    }

    static TargetEntity remapTarget(TargetEntity target, Map<String, String> mappings) {
        if (target != null) {
            target.goalId = map(mappings, SyncActions.TYPE_GOAL, target.goalId);
        }
        return target;
    }

    static MilestoneEntity remapMilestone(MilestoneEntity milestone,
                                          Map<String, String> mappings) {
        if (milestone != null) {
            milestone.goalId = map(mappings, SyncActions.TYPE_GOAL, milestone.goalId);
        }
        return milestone;
    }

    static PlanEntity remapPlan(PlanEntity plan, Map<String, String> mappings) {
        if (plan != null) {
            plan.goalId = map(mappings, SyncActions.TYPE_GOAL, plan.goalId);
        }
        return plan;
    }

    static PlanStepEntity remapStep(PlanStepEntity step, Map<String, String> mappings) {
        if (step != null) {
            step.planId = map(mappings, SyncActions.TYPE_PLAN, step.planId);
            step.taskId = map(mappings, SyncActions.TYPE_TASK, step.taskId);
        }
        return step;
    }

    static NoteEntity remapNote(NoteEntity note, Map<String, String> mappings) {
        if (note != null) {
            note.goalId = map(mappings, SyncActions.TYPE_GOAL, note.goalId);
            note.planId = map(mappings, SyncActions.TYPE_PLAN, note.planId);
            note.taskId = map(mappings, SyncActions.TYPE_TASK, note.taskId);
        }
        return note;
    }

    static String conflictTitle(String title, long now) {
        String base = title == null || title.isEmpty() ? "Untitled" : title;
        return base + " (cloud copy " + now + ")";
    }
}
