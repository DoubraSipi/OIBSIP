package com.oibsip.todoapp;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SignOutRulesTest {

    @Test
    public void pendingUploadBlocksSignOutUntilExplicitlyDiscarded() {
        assertTrue(SignOutRules.hasPendingChanges(1, 0));
        assertFalse(SignOutRules.canSignOut(1, 0, false));
        assertTrue(SignOutRules.shouldWarn(1, 0, false));
        assertTrue(SignOutRules.canSignOut(1, 0, true));
        assertFalse(SignOutRules.shouldWarn(1, 0, true));
    }

    @Test
    public void pendingDeleteBlocksSignOutUntilExplicitlyDiscarded() {
        assertTrue(SignOutRules.hasPendingChanges(0, 1));
        assertFalse(SignOutRules.canSignOut(0, 1, false));
        assertTrue(SignOutRules.canSignOut(0, 1, true));
    }

    @Test
    public void successfulSignOutRequiresNoPendingChanges() {
        assertFalse(SignOutRules.hasPendingChanges(0, 0));
        assertTrue(SignOutRules.canSignOut(0, 0, false));
        assertFalse(SignOutRules.shouldWarn(0, 0, false));
    }

    @Test
    public void failedSyncWithPendingChangesWantsAnotherAttempt() {
        assertTrue(SignOutRules.shouldRetrySync(2, 0, false));
        assertFalse(SignOutRules.shouldRetrySync(2, 0, true));
        assertFalse(SignOutRules.shouldRetrySync(0, 0, false));
    }
}
