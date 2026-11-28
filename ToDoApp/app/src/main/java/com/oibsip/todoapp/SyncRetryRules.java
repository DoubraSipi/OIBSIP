package com.oibsip.todoapp;

/** Pure retry and completion rules shared by WorkManager sync and sign-out. */
final class SyncRetryRules {

    static final int MAX_RUN_ATTEMPTS = 5;

    private SyncRetryRules() {
    }

    static boolean isActiveState(String state) {
        return "ENQUEUED".equals(state) || "RUNNING".equals(state) || "BLOCKED".equals(state);
    }

    static boolean isSuccessState(String state) {
        return "SUCCEEDED".equals(state);
    }

    static boolean isFailureState(String state) {
        return "FAILED".equals(state) || "CANCELLED".equals(state);
    }

    /** Retry only while signed in, work is incomplete and the bounded attempt budget remains. */
    static boolean shouldRetry(boolean signedIn, boolean incomplete, int runAttemptCount) {
        return signedIn && incomplete && runAttemptCount < MAX_RUN_ATTEMPTS;
    }
}
