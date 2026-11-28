package com.oibsip.todoapp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Deterministic note search, organisation and ordering rules. */
final class NoteOrganization {

    private NoteOrganization() {
    }

    /**
     * A note matches when every whitespace-separated query term appears (case-insensitively)
     * in at least one searchable field: title, body, category or tags.
     */
    static boolean matches(NoteEntity note, String query) {
        if (note == null) {
            return false;
        }
        if (query == null || query.trim().isEmpty()) {
            return true;
        }
        String haystack = value(note.title) + " " + value(note.body) + " "
                + value(note.category) + " " + value(note.tags);
        haystack = haystack.toLowerCase(Locale.ROOT);
        for (String term : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!term.isEmpty() && !haystack.contains(term)) {
                return false;
            }
        }
        return true;
    }

    static List<NoteEntity> filterAndSort(List<NoteEntity> notes, String query,
                                          String category, boolean pinnedOnly) {
        List<NoteEntity> result = new ArrayList<>();
        if (notes == null) {
            return result;
        }
        for (NoteEntity note : notes) {
            if (pinnedOnly && (note == null || !note.pinned)) {
                continue;
            }
            if (category != null && !category.isEmpty()
                    && (note == null || !category.equals(note.category))) {
                continue;
            }
            if (matches(note, query)) {
                result.add(note);
            }
        }
        Collections.sort(result, (a, b) -> {
            if (a.pinned != b.pinned) {
                return a.pinned ? -1 : 1;
            }
            int byDate = Long.compare(b.updatedAt, a.updatedAt);
            if (byDate != 0) {
                return byDate;
            }
            return value(a.title).compareToIgnoreCase(value(b.title));
        });
        return result;
    }

    private static String value(String text) {
        return text == null ? "" : text;
    }
}
