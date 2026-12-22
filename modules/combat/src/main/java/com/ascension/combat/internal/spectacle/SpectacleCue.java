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
    HUNT_HIT
}
