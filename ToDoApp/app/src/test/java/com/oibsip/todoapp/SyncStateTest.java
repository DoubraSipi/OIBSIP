package com.oibsip.todoapp;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SyncStateTest {

    @Test
    public void onlyPendingStatesNeedCloudWork() {
        assertTrue(SyncState.isPending(SyncState.PENDING_UPLOAD));
        assertTrue(SyncState.isPending(SyncState.PENDING_DELETE));
        assertFalse(SyncState.isPending(SyncState.LOCAL));
        assertFalse(SyncState.isPending(SyncState.SYNCED));
        assertFalse(SyncState.isPending(null));
    }

    @Test
    public void guestUpdatesStayLocalAndAccountUpdatesBecomePending() {
        assertEquals(SyncState.LOCAL,
                SyncActions.statusForUpdate(TaskEntity.OWNER_GUEST, SyncState.SYNCED));
        assertEquals(SyncState.PENDING_UPLOAD,
                SyncActions.statusForUpdate("uid-1", SyncState.SYNCED));
        assertEquals(SyncState.PENDING_UPLOAD,
                SyncActions.statusForUpdate("uid-1", null));
    }

    @Test
    public void existingPendingStateIsPreserved() {
        assertEquals(SyncState.PENDING_UPLOAD,
                SyncActions.statusForUpdate("uid-1", SyncState.PENDING_UPLOAD));
        assertEquals(SyncState.PENDING_DELETE,
                SyncActions.statusForUpdate("uid-1", SyncState.PENDING_DELETE));
    }
}
