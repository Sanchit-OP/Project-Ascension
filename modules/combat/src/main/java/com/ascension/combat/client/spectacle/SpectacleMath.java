package com.ascension.combat.client.spectacle;

/**
 * How big, how many and how long, for the effects in this package: numbers in, numbers out, so they can be checked without a client.
 * The limits come from docs/progression/combat-spectacle.md section 3.
 */
public final class SpectacleMath {

    /** Thorns in one ring round a target. Thirteen is also the last step of the veins. */
    public static final int RING_SLOTS = 13;
    /** Thorns ever drawn on one target: two rings. The stacks themselves have no cap. */
    public static final int MAX_THORNS = RING_SLOTS * 2;
    /** The ring starts to wilt this long before the stacks are lost. */
    public static final int WILT_TICKS = 30;
    /** The furthest any effect may turn the camera, in degrees. */
    public static final float MAX_KICK_DEGREES = 2.0f;

    private static final float KICK_DEGREES = 1.6f;
    private static final int KICK_TICKS = 8;

    private SpectacleMath() {
    }

    /** 0 for no stacks, then 1 to 4 as Corruption reaches 1, 4, 8 and 13. */
    public static int veinStage(int stacks) {
        return stacks >= 13 ? 4 : stacks >= 8 ? 3 : stacks >= 4 ? 2 : stacks >= 1 ? 1 : 0;
    }

    /** 0 while the stacks are safe, rising to 1 as the last of their time runs out. */
    public static float wilt(float ticksLeft) {
        return clamp(1.0f - ticksLeft / WILT_TICKS);
    }

    /** Thorn branches for a hit that took this share of the target's health: 5 for a scratch, 14 for all of it. */
    public static int branches(float share) {
        return 5 + Math.round(9.0f * root(share));
    }

    /** How far those branches reach, in blocks, on a target this tall. */
    public static float reach(float share, float targetHeight) {
        return (1.2f + 2.0f * root(share)) * Math.max(0.6f, Math.min(1.8f, targetHeight / 2.0f));
    }

    /** The camera's kick in degrees, this many ticks after the shot: at once, then settling. */
    public static float kick(float age) {
        if (age < 0.0f || age >= KICK_TICKS) {
            return 0.0f;
        }
        float left = 1.0f - age / KICK_TICKS;
        return KICK_DEGREES * left * left;
    }

    /** The share of the view a drawn bow takes away: the vanilla bow's 15% at full draw, and 7% more as a Hunt becomes ready. */
    public static float vanillaNarrowing(float ticks) {
        float drawn = clamp(ticks / 20.0f);
        return 0.15f * drawn * drawn;
    }

    public static float huntNarrowing(float ticks, int threshold) {
        return 0.07f * clamp((ticks - 20.0f) / (threshold - 20.0f));
    }

    /** Fast at first, then settling: 0 to 1. */
    public static float easeOut(float t) {
        float left = 1.0f - clamp(t);
        return 1.0f - left * left * left;
    }

    public static float clamp(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private static float root(float share) {
        return (float) Math.sqrt(clamp(share));
    }
}
