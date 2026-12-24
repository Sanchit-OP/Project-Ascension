package com.ascension.combat.internal.mechanics;

import com.ascension.combat.internal.net.DashPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * A quick run along the way the player faces (looking up or down changes nothing): real movement over a quarter of a second, seen by everybody, stopped by
 * whatever would stop them walking. Not {@link Blink}: Sanchit drew the line on 2026-09-08, a blink is an instant teleport and a dash is real movement.
 *
 * <p>A player is moved by their own client, so the server does not push: it decides whether there is a dash, which way and how far, and says so once
 * ({@link DashPayload}). The dasher's client does the moving ({@code client.Dashes}), as Cloudstep's does for its jump, and the other clients draw the trail.
 *
 * <p>The first dash was a push by {@code LivingEntity#knockback}, and nobody ever moved (found by Sanchit 2026-09-20, found out why 2026-12-24): that
 * method changes the speed the <em>server</em> keeps for a player and never tells their client. Vanilla's own knockback works only because being hurt also
 * sets {@code hurtMarked}, which is what sends it.
 */
public final class Dash {

    /** How long it takes. */
    public static final int TICKS = 5;
    /** What share of the way each of those ticks covers: quick off the mark, slowing at the end. Adds up to one. */
    private static final double[] SHARES = {0.24, 0.25, 0.22, 0.17, 0.12};

    private Dash() {
    }

    /** What share of the whole way is covered in this tick of it, from nought. */
    public static double share(int tick) {
        return tick < 0 || tick >= SHARES.length ? 0.0 : SHARES[tick];
    }

    /** Whether this player can dash at all now: not from a saddle, a seat or a bed. */
    public static boolean possible(ServerPlayer player) {
        return !player.isPassenger() && !player.isSleeping();
    }

    public static void forward(ServerPlayer player, double blocks, DashPayload.Trail trail) {
        new DashPayload(player.getId(), player.getYRot(), (float) blocks, trail).sendAround(player);
        Movements.moved(player);
    }
}
