package com.ascension.combat.client;

/**
 * When a press of the jump key is Cloudstep's extra jump and when it is not (the timing half of {@link CloudstepInput}).
 *
 * <p>Plain booleans in, one boolean out, no Minecraft types, so the rule is unit-tested ({@code CloudstepPressTest}).
 *
 * <p>The rule that matters: <b>the press that leaves the ground is the ground jump, never the extra one.</b> The client's end-of-tick
 * hook runs after the player has already moved, so on the tick a jump from the ground begins the player is no longer on the ground
 * and the key has just gone down: looked at on its own that is "a fresh press in the air". The first version of Cloudstep spent the
 * extra jump on it (2026-12-15: the cloud and the sound came with the first jump, and the press in the air found nothing left). So a
 * press only counts on a tick that follows at least one tick off the ground.
 */
final class CloudstepPress {

    private boolean wasJumping;
    private boolean wasGrounded;
    private boolean spent;

    /**
     * One client tick.
     *
     * @param jumping  whether the jump key is down this tick
     * @param grounded whether the player is somewhere the jump is given back: on the ground, in water or lava, on a ladder, riding,
     *                 flying or spectating
     * @return whether this tick holds a press that could be the extra jump; the caller then checks the rune and the guards and, if
     *         they agree, calls {@link #spend()}
     */
    boolean tick(boolean jumping, boolean grounded) {
        boolean pressed = jumping && !wasJumping;
        wasJumping = jumping;
        boolean leftTheGroundNow = wasGrounded;
        wasGrounded = grounded;
        if (grounded) {
            spent = false;
            return false;
        }
        return pressed && !leftTheGroundNow && !spent;
    }

    /** The extra jump was given: no more until the player touches down. */
    void spend() {
        spent = true;
    }

    /** No player any more (the world was left): forget everything. */
    void reset() {
        wasJumping = false;
        wasGrounded = false;
        spent = false;
    }
}
