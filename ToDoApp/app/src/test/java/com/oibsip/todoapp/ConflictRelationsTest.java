package com.oibsip.todoapp;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ConflictRelationsTest {

    @Test
    public void mappingsAreNamespacedByRecordType() {
        assertFalse(ConflictRelations.key("goal", "same")
                .equals(ConflictRelations.key("task", "same")));
        assertEquals("goal:g1", ConflictRelations.key(SyncActions.TYPE_GOAL, "g1"));
    }

    @Test
    public void rememberedMappingOnlyAppliesToItsOwnType() {
        Map<String, String> mappings = new HashMap<>();
        ConflictRelations.remember(mappings, SyncActions.TYPE_GOAL, "g1", "g1-copy");

        assertEquals("g1-copy",
                ConflictRelations.map(mappings, SyncActions.TYPE_GOAL, "g1"));
        assertEquals("t1",
                ConflictRelations.map(mappings, SyncActions.TYPE_TASK, "t1"));
        assertNull(ConflictRelations.map(mappings, SyncActions.TYPE_GOAL, null));
    }

    @Test
    public void taskConflictCopyRemapsEveryParentReference() {
        Map<String, String> mappings = new HashMap<>();
        ConflictRelations.remember(mappings, SyncActions.TYPE_GOAL, "g1", "g1-copy");
        ConflictRelations.remember(mappings, SyncActions.TYPE_TARGET, "tg1", "tg1-copy");
        ConflictRelations.remember(mappings, SyncActions.TYPE_PLAN, "p1", "p1-copy");
        ConflictRelations.remember(mappings, SyncActions.TYPE_STEP, "s1", "s1-copy");
        TaskEntity task = new TaskEntity();
        task.goalId = "g1";
        task.targetId = "tg1";
        task.planId = "p1";
        task.planStepId = "s1";

        ConflictRelations.remapTask(task, mappings);

        assertEquals("g1-copy", task.goalId);
        assertEquals("tg1-copy", task.targetId);
        assertEquals("p1-copy", task.planId);
        assertEquals("s1-copy", task.planStepId);
    }

    @Test
    public void childConflictCopiesRemapTheirParents() {
        Map<String, String> mappings = new HashMap<>();
        ConflictRelations.remember(mappings, SyncActions.TYPE_GOAL, "g1", "g1-copy");
        ConflictRelations.remember(mappings, SyncActions.TYPE_PLAN, "p1", "p1-copy");
        ConflictRelations.remember(mappings, SyncActions.TYPE_TASK, "t1", "t1-copy");

        TargetEntity target = new TargetEntity();
        target.goalId = "g1";
        MilestoneEntity milestone = new MilestoneEntity();
        milestone.goalId = "g1";
        PlanEntity plan = new PlanEntity();
        plan.goalId = "g1";
        PlanStepEntity step = new PlanStepEntity();
        step.planId = "p1";
        step.taskId = "t1";
        NoteEntity note = new NoteEntity();
        note.goalId = "g1";
        note.planId = "p1";
        note.taskId = "t1";

        ConflictRelations.remapTarget(target, mappings);
        ConflictRelations.remapMilestone(milestone, mappings);
        ConflictRelations.remapPlan(plan, mappings);
        ConflictRelations.remapStep(step, mappings);
        ConflictRelations.remapNote(note, mappings);

        assertEquals("g1-copy", target.goalId);
        assertEquals("g1-copy", milestone.goalId);
        assertEquals("g1-copy", plan.goalId);
        assertEquals("p1-copy", step.planId);
        assertEquals("t1-copy", step.taskId);
        assertEquals("g1-copy", note.goalId);
        assertEquals("p1-copy", note.planId);
        assertEquals("t1-copy", note.taskId);
    }

    @Test
    public void onlyCloudOwnedChildrenFollowConflictCopies() {
        assertTrue(ConflictRelations.isCloudOwned(SyncState.SYNCED));
        assertFalse(ConflictRelations.isCloudOwned(SyncState.PENDING_UPLOAD));
        assertFalse(ConflictRelations.isCloudOwned(SyncState.PENDING_DELETE));
        assertFalse(ConflictRelations.isCloudOwned(SyncState.LOCAL));
    }

    @Test
    public void conflictTitleKeepsOriginalTextAndIsUniquePerTimestamp() {
        assertEquals("Task (cloud copy 123)",
                ConflictRelations.conflictTitle("Task", 123L));
        assertEquals("Untitled (cloud copy 123)",
                ConflictRelations.conflictTitle(null, 123L));
        assertFalse(ConflictRelations.conflictTitle("Task", 123L)
                .equals(ConflictRelations.conflictTitle("Task", 124L)));
    }
}
