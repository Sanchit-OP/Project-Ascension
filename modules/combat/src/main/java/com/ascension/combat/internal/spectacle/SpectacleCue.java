package com.ascension.combat.internal.spectacle;

/**
 * A moment in a fight that players should see and hear (docs/progression/combat-spectacle.md section 8). The server says which moment it is, once;
 * the client decides what it looks like. A new item adds a cue here, not a new packet.
 */
public enum SpectacleCue {

    /** Heartwood of Pallas: a held draw has become a Hunt. Subject: who holds the bow. */
    HUNT_READY,

    /** A Hunt was loosed. Subject: the arrow. Other: who shot it. */
    HUNT_LOOSE,

    /** A Hunt landed in the world and hit nobody. Subject: the arrow. Direction: out of the surface it struck. */
    HUNT_MISS,

    /** Corruption changed on a target. Subject: the target. Count: its stacks. Strength: how much of its time is left, 1 when just refreshed. */
    CORRUPTION,

    /** A Hunt used up a target's Corruption. Subject: the target. Other: who shot it. Count: stacks used. Strength: the share of the target's health it took. */
    HUNT_HIT,

    /** Zonia's Hourglass has stopped time for a player. Subject: who. Count: ticks it still lasts. Strength: 1 as it begins, 0 for somebody who came upon it half way. */
    STASIS_BEGIN,

    /** Guardian's Wing caught a killing blow. Everything as in {@link #STASIS_BEGIN}. */
    SECOND_LIFE_BEGIN,

    /** Either of the two let its player go. Subject: who. */
    STASIS_END,

    /** Sterak's Harness put up its shield. Subject: the wearer. Count: the most ticks it can last. */
    LIFELINE,

    /** Somebody used their ultimate. Subject: who. Other: whom it is aimed at, or -1. Position: where it will strike. Direction: where they look. Count: the move. */
    ULTIMATE,

    /** Nobody Saw is about to cut one of its enemies. Subject: the enemy. Other: who used it. Count: which cut this is, from 1. */
    ULTIMATE_CUT,

    /** An ultimate ended before its time: its player died or left. Subject: who. */
    ULTIMATE_END,

    /** To one player only: this mob can be finished. Subject: the mob. Strength: from how many blocks. Count: the player's own rune path from 1, or 0. */
    FINISHABLE,

    /** Somebody finishes a mob. Subject: the mob. Other: who. Strength: their rune path, or -1. Count: 0 run through, 1 split, 2 unmade from afar. */
    FINISHER,

    /** A finisher was broken off and the mob is free. Subject: the mob. Other: who had it. */
    FINISHER_END
}
