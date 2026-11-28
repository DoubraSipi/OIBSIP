package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class GoalProgressTest {

    private static GoalEntity goal(String status) {
        GoalEntity goal = new GoalEntity();
        goal.status = status;
        return goal;
    }

    private static TargetEntity target(double current, double targetValue, boolean completed) {
        TargetEntity target = new TargetEntity();
        target.currentValue = current;
        target.targetValue = targetValue;
        target.completed = completed;
        return target;
    }

    private static MilestoneEntity milestone(boolean completed) {
        MilestoneEntity milestone = new MilestoneEntity();
        milestone.completed = completed;
        return milestone;
    }

    @Test
    public void completedGoalIsAlwaysFullProgress() {
        assertEquals(100, GoalProgress.percent(goal(GoalEntity.STATUS_COMPLETED),
                Collections.singletonList(target(1, 100, false)),
                Collections.singletonList(milestone(false))));
    }

    @Test
    public void goalWithoutTargetsOrMilestonesHasNoProgress() {
        assertEquals(0, GoalProgress.percent(goal(GoalEntity.STATUS_IN_PROGRESS),
                Collections.emptyList(), Collections.emptyList()));
        assertEquals(0, GoalProgress.percent(null, null, null));
    }

    @Test
    public void targetProgressIsAveragedAndCapped() {
        assertEquals(67, GoalProgress.percent(goal(GoalEntity.STATUS_IN_PROGRESS),
                Arrays.asList(target(50, 100, false), target(10, 20, false),
                        target(150, 100, false)), Collections.emptyList()));
    }

    @Test
    public void completedTargetCountsAsFullAndNegativeValuesAreClamped() {
        assertEquals(50, GoalProgress.percent(goal(GoalEntity.STATUS_IN_PROGRESS),
                Arrays.asList(target(0, 100, true), target(-5, 100, false)),
                Collections.emptyList()));
    }

    @Test
    public void milestoneProgressUsesCompletedOverTotal() {
        assertEquals(25, GoalProgress.percent(goal(GoalEntity.STATUS_IN_PROGRESS),
                Collections.emptyList(),
                Arrays.asList(milestone(true), milestone(false), milestone(false), milestone(false))));
    }

    @Test
    public void targetsAndMilestonesAreWeightedEqually() {
        assertEquals(50, GoalProgress.percent(goal(GoalEntity.STATUS_IN_PROGRESS),
                Collections.singletonList(target(50, 100, false)),
                Arrays.asList(milestone(true), milestone(false))));
    }
}
