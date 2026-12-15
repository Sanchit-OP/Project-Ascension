package com.ascension.combat.internal.rune.aetherwright;

/**
 * How high a jump of a given push goes, and the push for a given height, as the game moves a player: each tick the player rises by
 * its vertical speed, then the speed loses 0.08 and keeps 98% of what is left. A plain jump starts at 0.42 and tops out at about
 * 1.25 blocks, which is why it clears one block and not two.
 *
 * <p>Pure arithmetic, no Minecraft types, so Cloudstep's heights are unit-tested ({@code JumpPhysicsTest}) and the server (the
 * ground jump's strength) and the client (the mid-air push) work from the same numbers.
 */
public final class JumpPhysics {

    /** The push of an ordinary jump, and the base value of the jump-strength attribute. */
    public static final double VANILLA_PUSH = 0.42;

    /**
     * How far above a wall a jump has to top out to clear it. The game's own jump tops out 0.25 above one block (1.2522), so a
     * jump "that clears N blocks" is one that rises N + 0.25.
     */
    public static final double CLEARANCE = 0.25;

    private static final double GRAVITY = 0.08;
    private static final double KEEP = 0.98;

    private JumpPhysics() {
    }

    /** The height, in blocks, a jump that starts with vertical speed {@code push} (blocks a tick) reaches. */
    public static double apex(double push) {
        double speed = push;
        double height = 0.0;
        while (speed > 0.0) {
            height += speed;
            speed = (speed - GRAVITY) * KEEP;
        }
        return height;
    }

    /** The push that tops out exactly {@code height} blocks up. */
    public static double pushForApex(double height) {
        double low = 0.0;
        double high = 4.0;
        for (int i = 0; i < 60; i++) {
            double middle = (low + high) / 2.0;
            if (apex(middle) < height) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return (low + high) / 2.0;
    }

    /** The push of a jump that clears a wall {@code blocks} high (see {@link #CLEARANCE}). */
    public static double pushToClear(double blocks) {
        return pushForApex(blocks + CLEARANCE);
    }
}
