package com.ascension.combat.internal.ultimate;

import com.ascension.combat.api.rune.RunePath;
import net.minecraft.util.StringRepresentable;

/** The four moves, one for each rune path. Times are in ticks from the key press. */
public enum UltimateMove implements StringRepresentable {

    /** Vanguard: they drive their weapon into the ground, and a giant copy of it falls on the target. */
    LAST_WORD("last_word", 1.0f, 54, 3.5),
    /** Reaver: gone, up to five enemies are cut in turn, and all the cuts open at once when they stand past them. */
    NOBODY_SAW("nobody_saw", 1.0f, 52, 8.0),
    /** Aetherwright: they rise, the sky over the target breaks, and eight splinters of it come down one by one, the last the hardest. */
    FALLING_SKY("falling_sky", 1.0f, 64, 4.0),
    /** Bulwark: a ring that halves what allies inside it take, and closes with a shockwave. Half the damage, because it also protects. */
    HOLD_HERE("hold_here", 0.5f, 100, 5.0);

    /** How far off the ones that are laid on a place may be laid. */
    public static final double SIGHT = 24.0;

    private final String id;
    final float strength;
    final int length;
    /** How far from its middle it reaches. */
    public final double reach;

    UltimateMove(String id, float strength, int length, double reach) {
        this.id = id;
        this.strength = strength;
        this.length = length;
        this.reach = reach;
    }

    /** Whether the player's own body does it from its first tick to its last: they stand on firm ground, cannot walk, are not pushed, and blows count half. */
    public boolean isActed() {
        return this != HOLD_HERE;
    }

    /** Whether it is laid on a place, rather than round whoever uses it. */
    public boolean isPlaced() {
        return this == LAST_WORD || this == FALLING_SKY;
    }

    public static UltimateMove of(RunePath path) {
        return switch (path) {
            case VANGUARD -> LAST_WORD;
            case REAVER -> NOBODY_SAW;
            case AETHERWRIGHT -> FALLING_SKY;
            case BULWARK -> HOLD_HERE;
        };
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
