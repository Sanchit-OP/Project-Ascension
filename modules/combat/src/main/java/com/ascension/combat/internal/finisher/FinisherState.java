package com.ascension.combat.internal.finisher;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A player's finisher: the one being done now, and from when the next is allowed. Holds entity numbers, never entities (ADR-0007). */
final class FinisherState {

    Hold hold;
    /** The game time from which another may begin. */
    long readyAt;

    /** From the grab to the letting go. */
    static final class Hold {
        final int mob;
        final ResourceKey<Level> level;
        final boolean magic;
        int age;
        /** The killing blow is being dealt in this moment. */
        boolean killing;

        Hold(int mob, ResourceKey<Level> level, boolean magic) {
            this.mob = mob;
            this.level = level;
            this.magic = magic;
        }

        /** The tick in which it dies. */
        int kill() {
            return magic ? Finishers.UNMADE : Finishers.KILL;
        }

        int length() {
            return magic ? Finishers.UNMAKE_LENGTH : Finishers.LENGTH;
        }

        /** From this tick on a blow no longer breaks it off: the cut is made. */
        int sure() {
            return magic ? Finishers.UNMADE : Finishers.CUT;
        }
    }

    /** On the mob: until when it is held. It runs out by itself, whatever becomes of the player. */
    static final class Held {
        long until;
    }
}
