package com.oibsip.todoapp;

/** Pure decision rules for sign-out with local-first, possibly unsynced data. */
final class SignOutRules {

    private SignOutRules() {
    }

    static boolean hasPendingChanges(int pendingUploads, int pendingDeletes) {
        return pendingUploads > 0 || pendingDeletes > 0;
    }

    /** Sign-out is safe only when no pending writes remain or the user explicitly discards them. */
    static boolean canSignOut(int pendingUploads, int pendingDeletes, boolean discardConfirmed) {
        return !hasPendingChanges(pendingUploads, pendingDeletes) || discardConfirmed;
    }

    /** A warning is required whenever pending data would otherwise be removed from the cache. */
    static boolean shouldWarn(int pendingUploads, int pendingDeletes, boolean discardConfirmed) {
        return hasPendingChanges(pendingUploads, pendingDeletes) && !discardConfirmed;
    }

    /** After a sync attempt, retry while pending writes remain and that attempt did not succeed. */
    static boolean shouldRetrySync(int pendingUploads, int pendingDeletes, boolean syncSucceeded) {
        return hasPendingChanges(pendingUploads, pendingDeletes) && !syncSucceeded;
    }
}
