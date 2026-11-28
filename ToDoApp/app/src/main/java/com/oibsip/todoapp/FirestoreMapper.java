package com.oibsip.todoapp;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.HashMap;
import java.util.Map;

/** Maps local-first Room records to the per-user Firestore documents used by sync. */
final class FirestoreMapper {

    private FirestoreMapper() {
    }

    static Map<String, Object> toMap(TaskEntity task) {
        return toMap(task.ownerId, task);
    }

    static Map<String, Object> toMap(String uid, TaskEntity task) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", task.id);
        map.put("uid", uid);
        map.put("title", task.title);
        map.put("description", task.description == null ? "" : task.description);
        map.put("category", task.category == null ? "" : task.category);
        map.put("priority", task.priority);
        map.put("dueDate", task.dueDate);
        map.put("completed", task.completed);
        map.put("status", task.status == null ? TaskRules.STATUS_PENDING : task.status);
        map.put("completedAt", task.completedAt);
        map.put("reminderAt", task.reminderAt);
        map.put("goalId", nullable(task.goalId));
        map.put("targetId", nullable(task.targetId));
        map.put("planId", nullable(task.planId));
        map.put("planStepId", nullable(task.planStepId));
        map.put("createdAt", task.createdAt);
        map.put("updatedAt", task.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(String uid, ProfileEntity profile) {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", uid);
        map.put("fullName", profile.fullName == null ? "" : profile.fullName);
        map.put("email", profile.email == null ? "" : profile.email);
        map.put("createdAt", profile.createdAt);
        map.put("updatedAt", profile.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(GoalEntity goal) {
        return toMap(goal.ownerId, goal);
    }

    static Map<String, Object> toMap(String uid, GoalEntity goal) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", goal.id);
        map.put("uid", uid);
        map.put("title", goal.title);
        map.put("description", goal.description == null ? "" : goal.description);
        map.put("category", goal.category == null ? "" : goal.category);
        map.put("status", goal.status == null ? GoalEntity.STATUS_NOT_STARTED : goal.status);
        map.put("startDate", goal.startDate);
        map.put("deadline", goal.deadline);
        map.put("archived", goal.archived);
        map.put("reminderAt", goal.reminderAt);
        map.put("completedAt", goal.completedAt);
        map.put("createdAt", goal.createdAt);
        map.put("updatedAt", goal.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(TargetEntity target) {
        return toMap(target.ownerId, target);
    }

    static Map<String, Object> toMap(String uid, TargetEntity target) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", target.id);
        map.put("uid", uid);
        map.put("goalId", target.goalId);
        map.put("title", target.title);
        map.put("description", target.description == null ? "" : target.description);
        map.put("targetValue", target.targetValue);
        map.put("currentValue", target.currentValue);
        map.put("unit", target.unit == null ? "" : target.unit);
        map.put("deadline", target.deadline);
        map.put("completed", target.completed);
        map.put("createdAt", target.createdAt);
        map.put("updatedAt", target.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(MilestoneEntity milestone) {
        return toMap(milestone.ownerId, milestone);
    }

    static Map<String, Object> toMap(String uid, MilestoneEntity milestone) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", milestone.id);
        map.put("uid", uid);
        map.put("goalId", milestone.goalId);
        map.put("title", milestone.title);
        map.put("description", milestone.description == null ? "" : milestone.description);
        map.put("dueDate", milestone.dueDate);
        map.put("completed", milestone.completed);
        map.put("completedAt", milestone.completedAt);
        map.put("reminderAt", milestone.reminderAt);
        map.put("createdAt", milestone.createdAt);
        map.put("updatedAt", milestone.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(PlanEntity plan) {
        return toMap(plan.ownerId, plan);
    }

    static Map<String, Object> toMap(String uid, PlanEntity plan) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", plan.id);
        map.put("uid", uid);
        map.put("title", plan.title);
        map.put("description", plan.description == null ? "" : plan.description);
        map.put("objective", plan.objective == null ? "" : plan.objective);
        map.put("type", plan.type == null ? PlanEntity.TYPE_CUSTOM : plan.type);
        map.put("goalId", nullable(plan.goalId));
        map.put("priority", plan.priority);
        map.put("startDate", plan.startDate);
        map.put("endDate", plan.endDate);
        map.put("archived", plan.archived);
        map.put("reminderAt", plan.reminderAt);
        map.put("completedAt", plan.completedAt);
        map.put("createdAt", plan.createdAt);
        map.put("updatedAt", plan.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(PlanStepEntity step) {
        return toMap(step.ownerId, step);
    }

    static Map<String, Object> toMap(String uid, PlanStepEntity step) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", step.id);
        map.put("uid", uid);
        map.put("planId", step.planId);
        map.put("title", step.title);
        map.put("description", step.description == null ? "" : step.description);
        map.put("priority", step.priority);
        map.put("dueDate", step.dueDate);
        map.put("completed", step.completed);
        map.put("completedAt", step.completedAt);
        map.put("taskId", nullable(step.taskId));
        map.put("position", step.position);
        map.put("createdAt", step.createdAt);
        map.put("updatedAt", step.updatedAt);
        return map;
    }

    static Map<String, Object> toMap(NoteEntity note) {
        return toMap(note.ownerId, note);
    }

    static Map<String, Object> toMap(String uid, NoteEntity note) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", note.id);
        map.put("uid", uid);
        map.put("title", note.title);
        map.put("body", note.body == null ? "" : note.body);
        map.put("category", nullable(note.category));
        map.put("tags", nullable(note.tags));
        map.put("pinned", note.pinned);
        map.put("goalId", nullable(note.goalId));
        map.put("planId", nullable(note.planId));
        map.put("taskId", nullable(note.taskId));
        map.put("createdAt", note.createdAt);
        map.put("updatedAt", note.updatedAt);
        return map;
    }

    static TaskEntity fromDocument(DocumentSnapshot doc, String uid) {
        TaskEntity task = new TaskEntity();
        task.id = doc.getId();
        task.ownerId = uid;
        task.ownerType = "account";
        task.title = text(doc, "title");
        task.description = text(doc, "description");
        task.category = text(doc, "category");
        task.priority = intNumber(doc, "priority");
        task.dueDate = longNumber(doc, "dueDate");
        task.completed = bool(doc, "completed");
        task.status = text(doc, "status");
        task.completedAt = longNumber(doc, "completedAt");
        task.reminderAt = longNumber(doc, "reminderAt");
        task.goalId = nullableText(doc, "goalId");
        task.targetId = nullableText(doc, "targetId");
        task.planId = nullableText(doc, "planId");
        task.planStepId = nullableText(doc, "planStepId");
        TaskRules.normalize(task);
        task.createdAt = longNumber(doc, "createdAt");
        task.updatedAt = longNumber(doc, "updatedAt");
        task.syncStatus = SyncState.SYNCED;
        task.lastSyncedAt = System.currentTimeMillis();
        return task;
    }

    static TaskEntity fromDocumentLong(DocumentSnapshot doc, String uid) {
        return fromDocument(doc, uid);
    }

    static GoalEntity fromGoalDocument(DocumentSnapshot doc, String uid) {
        GoalEntity goal = new GoalEntity();
        goal.id = doc.getId();
        goal.ownerId = uid;
        goal.ownerType = "account";
        goal.title = text(doc, "title");
        goal.description = text(doc, "description");
        goal.category = text(doc, "category");
        goal.status = text(doc, "status");
        if (goal.status.isEmpty()) {
            goal.status = GoalEntity.STATUS_NOT_STARTED;
        }
        goal.startDate = longNumber(doc, "startDate");
        goal.deadline = longNumber(doc, "deadline");
        goal.archived = bool(doc, "archived");
        goal.reminderAt = longNumber(doc, "reminderAt");
        goal.completedAt = longNumber(doc, "completedAt");
        goal.createdAt = longNumber(doc, "createdAt");
        goal.updatedAt = longNumber(doc, "updatedAt");
        goal.syncStatus = SyncState.SYNCED;
        goal.lastSyncedAt = System.currentTimeMillis();
        return goal;
    }

    static TargetEntity fromTargetDocument(DocumentSnapshot doc, String uid) {
        TargetEntity target = new TargetEntity();
        target.id = doc.getId();
        target.goalId = text(doc, "goalId");
        target.ownerId = uid;
        target.title = text(doc, "title");
        target.description = text(doc, "description");
        target.targetValue = doubleNumber(doc, "targetValue");
        target.currentValue = doubleNumber(doc, "currentValue");
        target.unit = text(doc, "unit");
        target.deadline = longNumber(doc, "deadline");
        target.completed = bool(doc, "completed");
        target.createdAt = longNumber(doc, "createdAt");
        target.updatedAt = longNumber(doc, "updatedAt");
        target.syncStatus = SyncState.SYNCED;
        target.lastSyncedAt = System.currentTimeMillis();
        return target;
    }

    static MilestoneEntity fromMilestoneDocument(DocumentSnapshot doc, String uid) {
        MilestoneEntity milestone = new MilestoneEntity();
        milestone.id = doc.getId();
        milestone.goalId = text(doc, "goalId");
        milestone.ownerId = uid;
        milestone.title = text(doc, "title");
        milestone.description = text(doc, "description");
        milestone.dueDate = longNumber(doc, "dueDate");
        milestone.completed = bool(doc, "completed");
        milestone.completedAt = longNumber(doc, "completedAt");
        milestone.reminderAt = longNumber(doc, "reminderAt");
        milestone.createdAt = longNumber(doc, "createdAt");
        milestone.updatedAt = longNumber(doc, "updatedAt");
        milestone.syncStatus = SyncState.SYNCED;
        milestone.lastSyncedAt = System.currentTimeMillis();
        return milestone;
    }

    static PlanEntity fromPlanDocument(DocumentSnapshot doc, String uid) {
        PlanEntity plan = new PlanEntity();
        plan.id = doc.getId();
        plan.ownerId = uid;
        plan.ownerType = "account";
        plan.title = text(doc, "title");
        plan.description = text(doc, "description");
        plan.objective = text(doc, "objective");
        plan.type = text(doc, "type");
        if (plan.type.isEmpty()) {
            plan.type = PlanEntity.TYPE_CUSTOM;
        }
        plan.goalId = nullableText(doc, "goalId");
        plan.priority = intNumber(doc, "priority");
        plan.startDate = longNumber(doc, "startDate");
        plan.endDate = longNumber(doc, "endDate");
        plan.archived = bool(doc, "archived");
        plan.reminderAt = longNumber(doc, "reminderAt");
        plan.completedAt = longNumber(doc, "completedAt");
        plan.createdAt = longNumber(doc, "createdAt");
        plan.updatedAt = longNumber(doc, "updatedAt");
        plan.syncStatus = SyncState.SYNCED;
        plan.lastSyncedAt = System.currentTimeMillis();
        return plan;
    }

    static PlanStepEntity fromStepDocument(DocumentSnapshot doc, String uid) {
        PlanStepEntity step = new PlanStepEntity();
        step.id = doc.getId();
        step.planId = text(doc, "planId");
        step.ownerId = uid;
        step.title = text(doc, "title");
        step.description = text(doc, "description");
        step.priority = intNumber(doc, "priority");
        step.dueDate = longNumber(doc, "dueDate");
        step.completed = bool(doc, "completed");
        step.completedAt = longNumber(doc, "completedAt");
        step.taskId = nullableText(doc, "taskId");
        step.position = intNumber(doc, "position");
        step.createdAt = longNumber(doc, "createdAt");
        step.updatedAt = longNumber(doc, "updatedAt");
        step.syncStatus = SyncState.SYNCED;
        step.lastSyncedAt = System.currentTimeMillis();
        return step;
    }

    static NoteEntity fromNoteDocument(DocumentSnapshot doc, String uid) {
        NoteEntity note = new NoteEntity();
        note.id = doc.getId();
        note.ownerId = uid;
        note.ownerType = "account";
        note.title = text(doc, "title");
        note.body = text(doc, "body");
        note.category = nullableText(doc, "category");
        note.tags = nullableText(doc, "tags");
        note.pinned = bool(doc, "pinned");
        note.goalId = nullableText(doc, "goalId");
        note.planId = nullableText(doc, "planId");
        note.taskId = nullableText(doc, "taskId");
        note.createdAt = longNumber(doc, "createdAt");
        note.updatedAt = longNumber(doc, "updatedAt");
        note.syncStatus = SyncState.SYNCED;
        note.lastSyncedAt = System.currentTimeMillis();
        return note;
    }

    private static String nullable(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static String text(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private static String nullableText(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value == null || String.valueOf(value).isEmpty() ? null : String.valueOf(value);
    }

    private static int intNumber(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static long longNumber(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static double doubleNumber(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value instanceof Number ? ((Number) value).doubleValue() : 0D;
    }

    private static boolean bool(DocumentSnapshot doc, String key) {
        return Boolean.TRUE.equals(doc.get(key));
    }
}
