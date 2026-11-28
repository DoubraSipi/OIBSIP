package com.oibsip.todoapp;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SyncRetryRulesTest {

    @Test
    public void onlyActiveWorkStatesCountAsIncomplete() {
        assertTrue(SyncRetryRules.isActiveState("ENQUEUED"));
        assertTrue(SyncRetryRules.isActiveState("RUNNING"));
        assertTrue(SyncRetryRules.isActiveState("BLOCKED"));
        assertFalse(SyncRetryRules.isActiveState("SUCCEEDED"));
        assertFalse(SyncRetryRules.isActiveState("FAILED"));
        assertFalse(SyncRetryRules.isActiveState("CANCELLED"));
    }

    @Test
    public void terminalStatesAreClassifiedOnce() {
        assertTrue(SyncRetryRules.isSuccessState("SUCCEEDED"));
        assertFalse(SyncRetryRules.isSuccessState("FAILED"));
        assertTrue(SyncRetryRules.isFailureState("FAILED"));
        assertTrue(SyncRetryRules.isFailureState("CANCELLED"));
        assertFalse(SyncRetryRules.isFailureState("RUNNING"));
    }

    @Test
    public void retryRequiresAuthenticationIncompleteWorkAndRemainingBudget() {
        assertTrue(SyncRetryRules.shouldRetry(true, true, 0));
        assertTrue(SyncRetryRules.shouldRetry(true, true,
                SyncRetryRules.MAX_RUN_ATTEMPTS - 1));
        assertFalse(SyncRetryRules.shouldRetry(true, true,
                SyncRetryRules.MAX_RUN_ATTEMPTS));
        assertFalse(SyncRetryRules.shouldRetry(false, true, 0));
        assertFalse(SyncRetryRules.shouldRetry(true, false, 0));
    }
}
