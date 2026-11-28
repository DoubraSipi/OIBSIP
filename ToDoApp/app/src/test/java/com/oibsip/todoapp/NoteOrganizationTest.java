package com.oibsip.todoapp;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NoteOrganizationTest {

    private static NoteEntity note(String title, String body, String category,
                                   String tags, boolean pinned, long updatedAt) {
        NoteEntity note = new NoteEntity();
        note.title = title;
        note.body = body;
        note.category = category;
        note.tags = tags;
        note.pinned = pinned;
        note.updatedAt = updatedAt;
        return note;
    }

    @Test
    public void emptyQueryMatchesEverythingAndNullFieldsAreSafe() {
        NoteEntity note = new NoteEntity();
        assertTrue(NoteOrganization.matches(note, null));
        assertTrue(NoteOrganization.matches(note, "   "));
        assertFalse(NoteOrganization.matches(null, "anything"));
    }

    @Test
    public void searchIsCaseInsensitiveAcrossAllSearchableFields() {
        NoteEntity note = note("Meeting", "Discuss roadmap", "Work", "planning, team",
                false, 1);
        assertTrue(NoteOrganization.matches(note, "MEETING"));
        assertTrue(NoteOrganization.matches(note, "roadmap"));
        assertTrue(NoteOrganization.matches(note, "work"));
        assertTrue(NoteOrganization.matches(note, "TEAM"));
        assertFalse(NoteOrganization.matches(note, "missing"));
    }

    @Test
    public void everyTermMustMatchSomewhere() {
        NoteEntity note = note("Meeting", "Discuss roadmap", "Work", "planning",
                false, 1);
        assertTrue(NoteOrganization.matches(note, "meeting roadmap"));
        assertTrue(NoteOrganization.matches(note, "work planning"));
        assertFalse(NoteOrganization.matches(note, "meeting missing"));
    }

    @Test
    public void pinnedNotesComeFirstThenNewestFirst() {
        NoteEntity olderPinned = note("Pinned old", "", null, null, true, 100);
        NoteEntity newerNormal = note("New", "", null, null, false, 300);
        NoteEntity olderNormal = note("Old", "", null, null, false, 200);
        List<NoteEntity> result = NoteOrganization.filterAndSort(
                Arrays.asList(newerNormal, olderNormal, olderPinned), null, null, false);
        assertEquals(Arrays.asList(olderPinned, newerNormal, olderNormal), result);
    }

    @Test
    public void categoryAndPinnedFiltersAreCombinedWithSearch() {
        NoteEntity work = note("Work idea", "details", "Work", null, false, 300);
        NoteEntity home = note("Home idea", "details", "Home", null, true, 200);
        NoteEntity pinnedWork = note("Work pin", "details", "Work", null, true, 100);
        List<NoteEntity> all = Arrays.asList(work, home, pinnedWork);

        assertEquals(Arrays.asList(pinnedWork, work),
                NoteOrganization.filterAndSort(all, "work", "Work", false));
        assertEquals(Collections.singletonList(pinnedWork),
                NoteOrganization.filterAndSort(all, null, "Work", true));
        assertEquals(Collections.emptyList(),
                NoteOrganization.filterAndSort(all, "missing", null, false));
        assertEquals(Collections.emptyList(), NoteOrganization.filterAndSort(null, null, null, false));
    }
}
