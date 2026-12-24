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
    LIFELINE
}
