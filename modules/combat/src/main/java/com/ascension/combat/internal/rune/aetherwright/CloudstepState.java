package com.ascension.combat.internal.rune.aetherwright;

/**
 * Cloudstep's bookkeeping for one player: whether the extra jump of this airtime is spent, and the landing bonus's window and
 * cooldown (docs/technical/rune-system.md section 4.3).
 *
 * <p>Pure numbers and game ticks passed in, no entity and no world, so the rules are unit-tested ({@code CloudstepStateTest})
 * and nothing here can keep an entity alive (ADR-0007 rule 1). Not serialised: fight-local, like every rune's state.
 *
 * <p>The extra jump itself has no cooldown: it is free once per airtime, and spending it again needs a landing. Only the
 * <em>bonus</em> that follows a landing rests, so jumping over and over earns it once.
 */
public final class CloudstepState {

    private boolean jumped;
    private long windowStart;
    private long windowEnd;
    private long cooldownUntil;
    private double appliedSpeed;

    /** Whether the extra jump of this airtime has been spent. */
    public boolean jumped() {
        return jumped;
    }

    /** Spends this airtime's extra jump. Returns false if it was already spent. */
    public boolean spend() {
        if (jumped) {
            return false;
        }
        jumped = true;
        return true;
    }

    /**
     * The airtime is over (the player is on the ground, or in water, or on a ladder). If an extra jump was spent, they are on
     * solid ground and the bonus is not resting, the bonus starts; landing in water only ends the airtime.
     *
     * @return whether the bonus started now
     */
    public boolean land(long now, long windowTicks, long cooldownTicks, boolean onGround) {
        boolean earned = jumped && onGround && now >= cooldownUntil;
        jumped = false;
        if (earned) {
            windowStart = now;
            windowEnd = now + windowTicks;
            cooldownUntil = now + cooldownTicks;
        }
        return earned;
    }

    /** Whether the bonus is running at {@code now}. */
    public boolean active(long now) {
        return now < windowEnd;
    }

    /** How much of its time the bonus has left, 1 when it has just started and 0 when it is over. */
    public double remaining(long now) {
        if (!active(now) || windowEnd <= windowStart) {
            return 0.0;
        }
        return (double) (windowEnd - now) / (double) (windowEnd - windowStart);
    }

    /** The speed written to the player's modifier last time, so the same figure is not written (and synced) twice. */
    public double appliedSpeed() {
        return appliedSpeed;
    }

    public void applied(double speed) {
        this.appliedSpeed = speed;
    }

    /** The game tick the bonus ends at, 0 if it never ran. For the HUD. */
    public long windowEnd() {
        return windowEnd;
    }

    /** The game tick the bonus can start again at, 0 if it never ran. For the HUD. */
    public long cooldownUntil() {
        return cooldownUntil;
    }

    /** Whether there is anything for the per-tick check to do: an airtime to land from or a bonus to wind down. */
    public boolean busy(long now) {
        return jumped || active(now) || appliedSpeed != 0.0;
    }

    /** Forgets everything but the cooldown (the rune was swapped out, or the player died). */
    public void clear() {
        jumped = false;
        windowStart = 0L;
        windowEnd = 0L;
        appliedSpeed = 0.0;
    }

    /**
     * The speed bonus at {@code remaining} of the window, in the percent a player says it, rounded to {@code step} points so a
     * modifier that is rewritten (and so sent to the client) changes a few times, not every tick.
     */
    public static double speedAt(double peakPercent, double remaining, double step) {
        double raw = peakPercent * Math.max(0.0, Math.min(1.0, remaining));
        return step <= 0.0 ? raw : Math.round(raw / step) * step;
    }
}
