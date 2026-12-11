package com.oibsip.calculator.history;

import java.util.List;

/**
 * Persistence contract for calculation history.
 */
public interface HistoryRepository {

    void add(HistoryEntry entry);

    List<HistoryEntry> getAll();

    void clear();
}
