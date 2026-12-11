package com.oibsip.calculator.history;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class HistoryEntryTest {

    @Test
    public void storesAllRecordedValues() {
        HistoryEntry entry = new HistoryEntry("entry-1", "2 + 3", "5", 1_700_000_000_000L);

        assertEquals("entry-1", entry.getId());
        assertEquals("2 + 3", entry.getExpression());
        assertEquals("5", entry.getResult());
        assertEquals(1_700_000_000_000L, entry.getTimestamp());
    }

    @Test
    public void equalityIncludesEveryField() {
        HistoryEntry entry = new HistoryEntry("entry-1", "2 + 3", "5", 100L);

        assertEquals(entry, new HistoryEntry("entry-1", "2 + 3", "5", 100L));
        assertNotEquals(entry, new HistoryEntry("entry-2", "2 + 3", "5", 100L));
        assertNotEquals(entry, new HistoryEntry("entry-1", "2 + 4", "6", 100L));
        assertNotEquals(entry, new HistoryEntry("entry-1", "2 + 3", "5", 101L));
    }
}
