package com.ascension.core.api.journal;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Position;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * One thing told to the journal. Made by {@link Journal#entry}; holds names and numbers only, never the player or the world they
 * came from (ADR-0007). Without an open journal every method does nothing.
 */
public final class JournalEntry {

    private final Journal.Mark mark;
    private final String what;
    @Nullable
    private final JournalSink sink;
    private final Map<String, Object> fields = new LinkedHashMap<>();

    /** Use {@link Journal#entry}. */
    public JournalEntry(Journal.Mark mark, String what, @Nullable JournalSink sink) {
        this.mark = mark;
        this.what = what;
        this.sink = sink;
    }

    /** The player it is about: their name, their world and where they stand. */
    public JournalEntry who(ServerPlayer player) {
        return sink == null ? this : put("who", player.getScoreboardName()).at(player.level().dimension(), player.position());
    }

    /** Where it happened. */
    public JournalEntry at(ResourceKey<Level> world, Position place) {
        if (sink != null) {
            put("world", world.location().toString());
            put("x", Math.round(place.x()));
            put("y", Math.round(place.y()));
            put("z", Math.round(place.z()));
        }
        return this;
    }

    /** One more fact. {@code value} is a number, a boolean, a list or map of those, or anything whose text is meant. */
    public JournalEntry put(String key, Object value) {
        if (sink != null) {
            fields.put(key, value instanceof Number || value instanceof Boolean || value instanceof Map<?, ?> || value instanceof Iterable<?>
                    ? value : value.toString());
        }
        return this;
    }

    public void write() {
        if (sink != null) {
            sink.write(this);
        }
    }

    public Journal.Mark mark() {
        return mark;
    }

    public String what() {
        return what;
    }

    /** Everything put so far, in order. */
    public Map<String, Object> fields() {
        return fields;
    }
}
