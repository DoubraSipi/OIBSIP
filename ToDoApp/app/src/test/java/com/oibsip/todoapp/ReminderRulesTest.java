package com.oibsip.todoapp;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReminderRulesTest {

    @Test
    public void futureActiveReminderIsScheduledOnlyWhenAllPreferencesAllowIt() {
        assertTrue(ReminderRules.shouldSchedule(2000L, 1000L, true, true, true, true));
        assertFalse(ReminderRules.shouldSchedule(1000L, 1000L, true, true, true, true));
        assertFalse(ReminderRules.shouldSchedule(2000L, 1000L, false, true, true, true));
        assertFalse(ReminderRules.shouldSchedule(2000L, 1000L, true, false, true, true));
        assertFalse(ReminderRules.shouldSchedule(2000L, 1000L, true, true, false, true));
        assertFalse(ReminderRules.shouldSchedule(2000L, 1000L, true, true, true, false));
    }

    @Test
    public void workNameIsStableAndUniquePerRecord() {
        assertEquals("eto-reminder-task-abc", ReminderRules.workName("task", "abc"));
        assertFalse(ReminderRules.workName("task", "abc")
                .equals(ReminderRules.workName("goal", "abc")));
    }

    @Test
    public void notificationIdIsStableAndPositive() {
        int first = ReminderRules.notificationId("milestone", "m1");
        assertEquals(first, ReminderRules.notificationId("milestone", "m1"));
        assertTrue(first >= 0);
    }

    @Test
    public void onlyKnownRecordTypesAreAccepted() {
        assertTrue(ReminderRules.isKnownType("task"));
        assertTrue(ReminderRules.isKnownType("goal"));
        assertTrue(ReminderRules.isKnownType("milestone"));
        assertTrue(ReminderRules.isKnownType("plan"));
        assertFalse(ReminderRules.isKnownType("note"));
        assertFalse(ReminderRules.isKnownType(null));
    }

    @Test
    public void notificationIdsAndWorkNamesAreNamespacedByRecordType() {
        assertFalse(ReminderRules.notificationId("task", "same")
                == ReminderRules.notificationId("goal", "same"));
        assertFalse(ReminderRules.workName("task", "same")
                .equals(ReminderRules.workName("goal", "same")));
    }
}
