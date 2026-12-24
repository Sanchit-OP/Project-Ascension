package com.ascension.combat.internal.lingering;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ascension.combat.api.lingering.LingeringKind;

import net.minecraft.core.Holder;

import org.jetbrains.annotations.Nullable;

/**
 * Everything that lingers in one world: who carries what, from whom, and when its next beat falls. Ids and numbers only (ADR-0007); it hangs on the
 * level itself, so it goes when the level goes. No Minecraft world is needed to reason about it, which is why the rules are tested here.
 */
final class LingeringLedger {

    /** More than this on one target at a time is a mistake of the caller's, and is not taken in. */
    static final int MOST_ON_ONE = 24;

    /** One beat that is due. {@code raw} is before the target's defence. */
    record Beat(UUID target, Holder<LingeringKind> kind, @Nullable UUID by, float raw) {
    }

    private static final class Entry {
        private final Holder<LingeringKind> kind;
        private @Nullable UUID by;
        /** What one beat of one hit deals; for a debt, all that is still owed. */
        private float worth;
        private int stacks = 1;
        private long next;
        private long end;

        private Entry(Holder<LingeringKind> kind, @Nullable UUID by) {
            this.kind = kind;
            this.by = by;
        }

        private boolean isDebt() {
            return kind.value().again() == LingeringKind.Again.ADD;
        }

        private long beatsLeft() {
            return next > end ? 0 : (end - next) / kind.value().interval() + 1;
        }

        private float beat() {
            float raw = isDebt() ? worth / Math.max(1, beatsLeft()) : worth * stacks;
            if (isDebt()) {
                worth -= raw;
            }
            next += kind.value().interval();
            return raw;
        }
    }

    private final Map<UUID, List<Entry>> byTarget = new HashMap<>();
    private long soonest = Long.MAX_VALUE;

    /** @param whole what this hit is worth over the kind's whole length, before the target's defence */
    boolean set(UUID target, Holder<LingeringKind> held, @Nullable UUID by, float whole, long now) {
        LingeringKind kind = held.value();
        if (!(whole > 0.0f)) {
            return false;
        }
        Entry entry = find(target, held, kind.again() == LingeringKind.Again.EACH ? by : null, kind.again() == LingeringKind.Again.EACH);
        float worth = kind.again() == LingeringKind.Again.ADD ? whole : whole / kind.beats();
        if (entry == null) {
            List<Entry> on = byTarget.computeIfAbsent(target, any -> new ArrayList<>(2));
            if (on.size() >= MOST_ON_ONE) {
                return false;
            }
            entry = new Entry(held, by);
            entry.worth = worth;
            entry.next = now + kind.interval();
            entry.end = now + kind.duration();
            on.add(entry);
            soonest = Math.min(soonest, entry.next);
            return true;
        }
        switch (kind.again()) {
            case ONE -> {
                boolean same = java.util.Objects.equals(entry.by, by);
                if (!same && worth < entry.worth) {
                    return false;
                }
                entry.by = by;
                entry.worth = worth;
            }
            case EACH -> entry.worth = worth;
            case STACK -> {
                entry.stacks = Math.min(entry.stacks + 1, kind.stacks());
                entry.worth = Math.max(entry.worth, worth);
                entry.by = by;
            }
            case ADD -> {
                entry.worth += worth;
                entry.by = by;
            }
        }
        // It lasts longer, and nothing else about its time changes: the next beat falls when it would have fallen.
        entry.end = Math.max(entry.end, now + kind.duration());
        return true;
    }

    private @Nullable Entry find(UUID target, Holder<LingeringKind> kind, @Nullable UUID by, boolean ofThisOne) {
        for (Entry entry : byTarget.getOrDefault(target, List.of())) {
            if (entry.kind.equals(kind) && (!ofThisOne || java.util.Objects.equals(entry.by, by))) {
                return entry;
            }
        }
        return null;
    }

    /** The beats that fall now. Whatever has none left is forgotten. */
    List<Beat> due(long now) {
        if (now < soonest) {
            return List.of();
        }
        List<Beat> beats = new ArrayList<>();
        soonest = Long.MAX_VALUE;
        for (Iterator<Map.Entry<UUID, List<Entry>>> all = byTarget.entrySet().iterator(); all.hasNext();) {
            Map.Entry<UUID, List<Entry>> one = all.next();
            for (Iterator<Entry> on = one.getValue().iterator(); on.hasNext();) {
                Entry entry = on.next();
                if (entry.next <= now) {
                    beats.add(new Beat(one.getKey(), entry.kind, entry.by, entry.beat()));
                }
                if (entry.beatsLeft() == 0) {
                    on.remove();
                } else {
                    soonest = Math.min(soonest, entry.next);
                }
            }
            if (one.getValue().isEmpty()) {
                all.remove();
            }
        }
        return beats;
    }

    float left(UUID target, Holder<LingeringKind> kind) {
        float left = 0.0f;
        for (Entry entry : byTarget.getOrDefault(target, List.of())) {
            if (entry.kind.equals(kind)) {
                left += entry.isDebt() ? entry.worth : entry.worth * entry.stacks * entry.beatsLeft();
            }
        }
        return left;
    }

    float ease(UUID target, Holder<LingeringKind> kind, float share) {
        float before = left(target, kind);
        for (Entry entry : byTarget.getOrDefault(target, List.of())) {
            if (entry.kind.equals(kind)) {
                entry.worth *= 1.0f - Math.clamp(share, 0.0f, 1.0f);
            }
        }
        return before - left(target, kind);
    }

    void end(UUID target, Holder<LingeringKind> kind) {
        List<Entry> on = byTarget.get(target);
        if (on != null && on.removeIf(entry -> entry.kind.equals(kind)) && on.isEmpty()) {
            byTarget.remove(target);
        }
    }

    void forget(UUID target) {
        byTarget.remove(target);
    }

    int targets() {
        return byTarget.size();
    }

    boolean isEmpty() {
        return byTarget.isEmpty();
    }
}
