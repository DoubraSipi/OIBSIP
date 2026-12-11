package com.oibsip.calculator.history;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Stores calculation history locally as JSON in {@link SharedPreferences}.
 */
public final class SharedPreferencesHistoryRepository implements HistoryRepository {

    static final int MAX_ENTRIES = 100;

    private static final String PREFS_NAME = "calculator_history";
    private static final String KEY_ENTRIES = "entries";

    private final HistoryStorage storage;

    public SharedPreferencesHistoryRepository(Context context) {
        this(new PreferencesHistoryStorage(
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)));
    }

    SharedPreferencesHistoryRepository(HistoryStorage storage) {
        this.storage = Objects.requireNonNull(storage, "storage");
    }

    @Override
    public synchronized void add(HistoryEntry entry) {
        Objects.requireNonNull(entry, "entry");

        List<HistoryEntry> entries = HistoryJsonCodec.decode(storage.read());
        entries.add(0, entry);
        if (entries.size() > MAX_ENTRIES) {
            entries = new ArrayList<>(entries.subList(0, MAX_ENTRIES));
        }
        storage.write(HistoryJsonCodec.encode(entries));
    }

    @Override
    public synchronized List<HistoryEntry> getAll() {
        List<HistoryEntry> entries = HistoryJsonCodec.decode(storage.read());
        entries.sort(Comparator.comparingLong(HistoryEntry::getTimestamp).reversed());
        return Collections.unmodifiableList(entries);
    }

    @Override
    public synchronized void clear() {
        storage.clear();
    }

    interface HistoryStorage {
        String read();

        void write(String value);

        void clear();
    }

    private static final class PreferencesHistoryStorage implements HistoryStorage {

        private final SharedPreferences preferences;

        private PreferencesHistoryStorage(SharedPreferences preferences) {
            this.preferences = preferences;
        }

        @Override
        public String read() {
            return preferences.getString(KEY_ENTRIES, null);
        }

        @Override
        public void write(String value) {
            preferences.edit().putString(KEY_ENTRIES, value).apply();
        }

        @Override
        public void clear() {
            preferences.edit().remove(KEY_ENTRIES).apply();
        }
    }
}
