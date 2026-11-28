package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PlanProgressTest {

    private static final long NOW = 1_000_000L;

    private static PlanEntity plan(long start, long completedAt, boolean archived) {
        PlanEntity plan = new PlanEntity();
        plan.startDate = start;
        plan.completedAt = completedAt;
        plan.archived = archived;
        return plan;
    }

    private static PlanStepEntity step(boolean completed) {
        PlanStepEntity step = new PlanStepEntity();
        step.completed = completed;
        return step;
    }

    @Test
    public void planWithoutStepsHasNoProgressAndIsNotComplete() {
        PlanEntity plan = plan(0, 0, false);
        assertEquals(0, PlanProgress.percent(plan, null));
        assertEquals(0, PlanProgress.percent(plan, Collections.emptyList()));
        assertFalse(PlanProgress.allStepsComplete(null));
        assertFalse(PlanProgress.allStepsComplete(Collections.emptyList()));
        assertFalse(PlanProgress.isCompleted(plan));
    }

    @Test
    public void progressIsCompletedStepsOverTotalSteps() {
        PlanEntity plan = plan(0, 0, false);
        assertEquals(0, PlanProgress.percent(null, Collections.singletonList(step(false))));
        assertEquals(50, PlanProgress.percent(plan,
                Arrays.asList(step(true), step(false))));
        assertEquals(67, PlanProgress.percent(plan,
                Arrays.asList(step(true), step(true), step(false))));
        assertFalse(PlanProgress.allStepsComplete(
                Arrays.asList(step(true), step(false))));
    }

    @Test
    public void allStepsCompleteMeansFullProgress() {
        PlanEntity plan = plan(0, 0, false);
        assertTrue(PlanProgress.allStepsComplete(
                Arrays.asList(step(true), step(true))));
        assertEquals(100, PlanProgress.percent(plan,
                Arrays.asList(step(true), step(true))));
    }

    @Test
    public void upcomingUsesFutureStartAndNotCompleted() {
        assertTrue(PlanProgress.isUpcoming(plan(NOW + 1, 0, false), NOW));
        assertFalse(PlanProgress.isUpcoming(plan(NOW, 0, false), NOW));
        assertFalse(PlanProgress.isUpcoming(plan(NOW + 1, NOW, false), NOW));
        assertFalse(PlanProgress.isUpcoming(null, NOW));
    }

    @Test
    public void completedPlanIsNeitherUpcomingNorActive() {
        PlanEntity plan = plan(NOW + 100, NOW, false);
        assertTrue(PlanProgress.isCompleted(plan));
        assertFalse(PlanProgress.isUpcoming(plan, NOW));
        assertFalse(PlanProgress.isActive(plan, NOW));
    }

    @Test
    public void activePlansAreNeitherUpcomingCompletedNorArchived() {
        assertTrue(PlanProgress.isActive(plan(0, 0, false), NOW));
        assertTrue(PlanProgress.isActive(plan(NOW, 0, false), NOW));
        assertFalse(PlanProgress.isActive(plan(NOW + 1, 0, false), NOW));
        assertFalse(PlanProgress.isActive(plan(0, 0, true), NOW));
        assertFalse(PlanProgress.isActive(null, NOW));
    }

    @Test
    public void archivedPlansAreExcludedFromEveryStatus() {
        PlanEntity archived = plan(NOW + 100, NOW, true);
        assertFalse(PlanProgress.isUpcoming(archived, NOW));
        assertFalse(PlanProgress.isCompleted(archived));
        assertFalse(PlanProgress.isActive(archived, NOW));
    }
}
