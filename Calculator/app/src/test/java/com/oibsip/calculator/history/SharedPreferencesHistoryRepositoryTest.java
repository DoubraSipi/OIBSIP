package com.oibsip.calculator.history;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class SharedPreferencesHistoryRepositoryTest {

    private final InMemoryStorage storage = new InMemoryStorage();
    private final SharedPreferencesHistoryRepository repository =
            new SharedPreferencesHistoryRepository(storage);

    @Test
    public void storesEntriesNewestFirst() {
        repository.add(new HistoryEntry("a", "1+1", "2", 100L));
        repository.add(new HistoryEntry("b", "2+2", "4", 300L));
        repository.add(new HistoryEntry("c", "3+3", "6", 200L));

        List<HistoryEntry> entries = repository.getAll();

        assertEquals(3, entries.size());
        assertEquals("b", entries.get(0).getId());
        assertEquals("c", entries.get(1).getId());
        assertEquals("a", entries.get(2).getId());
    }

    @Test
    public void persistsAcrossRepositoryInstances() {
        repository.add(new HistoryEntry("a", "7×8", "56", 100L));

        SharedPreferencesHistoryRepository reopened =
                new SharedPreferencesHistoryRepository(storage);

        List<HistoryEntry> entries = reopened.getAll();
        assertEquals(1, entries.size());
        assertEquals("56", entries.get(0).getResult());
    }

    @Test
    public void clearRemovesAllEntries() {
        repository.add(new HistoryEntry("a", "1+1", "2", 100L));
        repository.clear();

        assertTrue(repository.getAll().isEmpty());
        assertNull(storage.value);
    }

    @Test
    public void keepsOnlyMostRecentEntries() {
        for (int i = 0; i < SharedPreferencesHistoryRepository.MAX_ENTRIES + 5; i++) {
            repository.add(new HistoryEntry("entry-" + i, "1+" + i, String.valueOf(1 + i), i));
        }

        List<HistoryEntry> entries = repository.getAll();
        assertEquals(SharedPreferencesHistoryRepository.MAX_ENTRIES, entries.size());
        assertEquals("entry-104", entries.get(0).getId());
        assertEquals("entry-5", entries.get(entries.size() - 1).getId());
    }

    @Test
    public void ignoresCorruptStoredData() {
        storage.value = "{corrupt";

        assertTrue(repository.getAll().isEmpty());

        repository.add(new HistoryEntry("a", "1+1", "2", 100L));
        assertEquals(1, repository.getAll().size());
    }

    private static final class InMemoryStorage
            implements SharedPreferencesHistoryRepository.HistoryStorage {

        private String value;

        @Override
        public String read() {
            return value;
        }

        @Override
        public void write(String value) {
            this.value = value;
        }

        @Override
        public void clear() {
            value = null;
        }
    }
}
