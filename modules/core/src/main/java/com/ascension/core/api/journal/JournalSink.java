package com.ascension.core.api.journal;

/** Whoever keeps the journal. Exactly one, through {@link Journal#register}. */
public interface JournalSink {

    /** Whether entries are wanted right now; asked before each one is put together. */
    boolean isOpen();

    /** Take one entry. Called from any thread, and must never wait: if there is no room, let the entry go. */
    void write(JournalEntry entry);
}
