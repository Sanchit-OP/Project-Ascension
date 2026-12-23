package com.ascension.combat.internal.ultimate;

import com.ascension.combat.api.rune.RunePath;
import net.minecraft.util.StringRepresentable;

/** The four moves, one for each rune path. Times are in ticks from the key press. */
public enum UltimateMove implements StringRepresentable {

    /** Vanguard: a giant copy of the weapon falls on the target. */
    LAST_WORD("last_word", 1.0f, 50),
    /** Reaver: gone, and up to five enemies are cut in turn. */
    NOBODY_SAW("nobody_saw", 1.0f, 50),
    /** Aetherwright: eight lights come down one by one. */
    FALLING_SKY("falling_sky", 1.0f, 50),
    /** Bulwark: a ring that halves what allies inside it take, and closes with a shockwave. Half the damage, because it also protects. */
    HOLD_HERE("hold_here", 0.5f, 100);

    private final String id;
    final float strength;
    final int length;

    UltimateMove(String id, float strength, int length) {
        this.id = id;
        this.strength = strength;
        this.length = length;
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
