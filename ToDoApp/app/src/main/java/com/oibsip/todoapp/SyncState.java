package com.oibsip.todoapp;

/** Shared local-first synchronisation states. */
final class SyncState {

    static final String LOCAL = "LOCAL_ONLY";
    static final String PENDING_UPLOAD = "PENDING_UPLOAD";
    static final String PENDING_DELETE = "PENDING_DELETE";
    static final String SYNCED = "SYNCED";

    private SyncState() {
    }

    static boolean isPending(String status) {
        return PENDING_UPLOAD.equals(status) || PENDING_DELETE.equals(status);
    }
}
