package com.ascension.combat.internal.mechanics;

import com.ascension.combat.internal.lingering.Lingering;
import com.ascension.combat.internal.ultimate.Ultimates;

/**
 * Damage of ours that is dealt by a player with a weapon in hand and is still no hit with that weapon: an ultimate's blow, a beat of damage over time.
 * Whatever a weapon does on a hit asks this first, or every one of those would set it off again.
 */
public final class NoHit {

    private NoHit() {
    }

    public static boolean now() {
        return Ultimates.isStriking() || Lingering.isBeat();
    }
}
