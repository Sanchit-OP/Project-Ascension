package com.ascension.core.api.journal;

import com.ascension.core.internal.JournalHolder;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tell the server's journal something, or say that yours keeps it.
 *
 * <pre>{@code
 * Journal.entry(Journal.Mark.GOOD, "gate_lit").who(player).put("planet", id.toString()).write();
 * }</pre>
 *
 * <p>Cheap to call from the server thread at the moment something happens: with no journal open it does nothing at all, and
 * with one it copies a few values into a queue. It is not for things that happen every tick.
 *
 * <p>What may be told: names, places, numbers, ids. Never an IP address, a player's uuid, a token or what was said in chat.
 */
public final class Journal {

    /** What an entry means to whoever reads the journal afterwards. */
    public enum Mark {
        /** Something the players achieved or enjoyed: a gate lit, a ship across. */
        GOOD,
        /** One of our own safety nets had to act: a ship parked, a rider sat down again. Not an error, but somebody should ask why. */
        GUARD,
        /** Something that was used or happened, to be counted: a finisher, a quest. */
        PLAY
    }

    private Journal() {
    }

    /**
     * Keep the journal.
     *
     * @throws IllegalStateException if somebody already does
     */
    public static void register(JournalSink sink) {
        JournalHolder.get().register(sink);
    }

    /** Whether anybody is writing right now. Only worth asking before preparing something expensive. */
    public static boolean isOpen() {
        return JournalHolder.get().isOpen();
    }

    /** A new entry. Nothing is told until {@link JournalEntry#write()}. */
    public static JournalEntry entry(Mark mark, String what) {
        return JournalHolder.get().entry(mark, what);
    }

    /** Offer facts about a world, asked for about once a minute and when the server has just stood still. Register during mod setup. */
    public static void describeWorld(WorldProbe probe) {
        JournalHolder.get().describeWorld(probe);
    }

    /** Offer facts about a player, asked for once a minute. Register during mod setup. */
    public static void describePlayer(PlayerProbe probe) {
        JournalHolder.get().describePlayer(probe);
    }

    /** For whoever keeps the journal: collects what every {@link WorldProbe} has to say about {@code level}. Server thread. */
    public static void ask(ServerLevel level, BiConsumer<String, Object> tell) {
        JournalHolder.get().ask(level, tell);
    }

    /** For whoever keeps the journal: collects what every {@link PlayerProbe} has to say about {@code player}. Server thread. */
    public static void ask(ServerPlayer player, BiConsumer<String, Object> tell) {
        JournalHolder.get().ask(player, tell);
    }
}
