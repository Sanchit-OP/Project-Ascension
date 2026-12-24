package com.ascension.core.internal;

import com.ascension.core.api.journal.Journal;
import com.ascension.core.api.journal.JournalEntry;
import com.ascension.core.api.journal.JournalSink;
import com.ascension.core.api.journal.PlayerProbe;
import com.ascension.core.api.journal.WorldProbe;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Who keeps the journal, and who has something to say when it asks. Holds registrations only, for the life of the game. */
public final class JournalHolder {

    private static final Logger LOGGER = LoggerFactory.getLogger(JournalHolder.class);

    private static final JournalHolder INSTANCE = new JournalHolder();

    @Nullable
    private volatile JournalSink sink;
    private final List<WorldProbe> worldProbes = new CopyOnWriteArrayList<>();
    private final List<PlayerProbe> playerProbes = new CopyOnWriteArrayList<>();

    /** Package-private so tests can build their own. */
    JournalHolder() {
    }

    public static JournalHolder get() {
        return INSTANCE;
    }

    public synchronized void register(JournalSink newSink) {
        if (sink != null) {
            throw new IllegalStateException("A journal is already kept; only one module may keep it (ascension-journal).");
        }
        sink = newSink;
    }

    public boolean isOpen() {
        JournalSink now = sink;
        return now != null && now.isOpen();
    }

    public JournalEntry entry(Journal.Mark mark, String what) {
        JournalSink now = sink;
        return new JournalEntry(mark, what, now != null && now.isOpen() ? now : null);
    }

    public void describeWorld(WorldProbe probe) {
        worldProbes.add(probe);
    }

    public void describePlayer(PlayerProbe probe) {
        playerProbes.add(probe);
    }

    /** Asks everybody who offered. One that fails is not asked again: a broken fact must not cost the server its tick. */
    public void ask(ServerLevel level, BiConsumer<String, Object> tell) {
        for (WorldProbe probe : worldProbes) {
            try {
                probe.describe(level, tell);
            } catch (RuntimeException | LinkageError failure) {
                worldProbes.remove(probe);
                LOGGER.warn("{} could not describe a world for the journal and is not asked again", probe.getClass().getName(), failure);
            }
        }
    }

    /** As {@link #ask(ServerLevel, BiConsumer)}, about a player. */
    public void ask(ServerPlayer player, BiConsumer<String, Object> tell) {
        for (PlayerProbe probe : playerProbes) {
            try {
                probe.describe(player, tell);
            } catch (RuntimeException | LinkageError failure) {
                playerProbes.remove(probe);
                LOGGER.warn("{} could not describe a player for the journal and is not asked again", probe.getClass().getName(), failure);
            }
        }
    }
}
