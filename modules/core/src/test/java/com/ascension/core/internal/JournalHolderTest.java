package com.ascension.core.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.core.api.journal.Journal;
import com.ascension.core.api.journal.JournalEntry;
import com.ascension.core.api.journal.JournalSink;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JournalHolderTest {

    private static final class Kept implements JournalSink {
        final List<JournalEntry> entries = new ArrayList<>();
        boolean open = true;

        @Override
        public boolean isOpen() {
            return open;
        }

        @Override
        public void write(JournalEntry entry) {
            entries.add(entry);
        }
    }

    @Test
    void withoutAJournalNothingIsKeptAndNothingFails() {
        JournalHolder holder = new JournalHolder();
        assertFalse(holder.isOpen());
        JournalEntry entry = holder.entry(Journal.Mark.GOOD, "gate_lit").put("planet", "moon");
        entry.write();
        assertTrue(entry.fields().isEmpty(), "nothing is even collected");
    }

    @Test
    void anEntryReachesTheJournalWithPlainValues() {
        JournalHolder holder = new JournalHolder();
        Kept kept = new Kept();
        holder.register(kept);
        holder.entry(Journal.Mark.PLAY, "finisher").put("seconds", 1.5).put("weapon", new StringBuilder("sword")).write();
        assertEquals(1, kept.entries.size());
        assertEquals("finisher", kept.entries.getFirst().what());
        assertEquals(1.5, kept.entries.getFirst().fields().get("seconds"));
        assertEquals("sword", kept.entries.getFirst().fields().get("weapon"), "anything else is kept as its text, never as the object");
    }

    @Test
    void aClosedJournalIsToldNothing() {
        JournalHolder holder = new JournalHolder();
        Kept kept = new Kept();
        kept.open = false;
        holder.register(kept);
        holder.entry(Journal.Mark.GUARD, "crossing_parked").put("n", 1).write();
        assertTrue(kept.entries.isEmpty());
    }

    @Test
    void onlyOneMayKeepIt() {
        JournalHolder holder = new JournalHolder();
        holder.register(new Kept());
        assertThrows(IllegalStateException.class, () -> holder.register(new Kept()));
    }
}
