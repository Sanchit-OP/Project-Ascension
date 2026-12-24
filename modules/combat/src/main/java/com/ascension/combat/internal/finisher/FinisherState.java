package com.ascension.combat.internal.finisher;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A player's finisher: the one being done now, and from when the next is allowed. Holds entity numbers, never entities (ADR-0007). */
final class FinisherState {

    Hold hold;
    /** The game time from which another may begin. */
    long readyAt;

    /** From the grab to the letting go. */
    static final class Hold {
        final int mob;
        final ResourceKey<Level> level;
        final FinishStyle style;
        /** Level, from the player to the mob when it began. */
        final Vec3 way;
        int age;
        /** The killing blow is being dealt in this moment. */
        boolean killing;

        Hold(int mob, ResourceKey<Level> level, FinishStyle style, Vec3 way) {
            this.mob = mob;
            this.level = level;
            this.style = style;
            this.way = way;
        }
    }

    /** On the mob: until when it is held. It runs out by itself, whatever becomes of the player. */
    static final class Held {
        long until;
    }
}
