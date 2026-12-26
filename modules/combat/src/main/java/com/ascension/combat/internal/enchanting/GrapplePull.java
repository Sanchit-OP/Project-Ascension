package com.ascension.combat.internal.enchanting;

import net.minecraft.world.phys.Vec3;

/**
 * How hard a player must be thrown to come down where the hook has bitten. The game's own rules for somebody in the air, turned round: each tick they move, then
 * fall by the gravity, and keep 0.98 of their speed upward and 0.91 of it sideways (0.6 of that in the tick that leaves the ground). So it fits every world's
 * gravity. Pure arithmetic, tested without a game.
 */
final class GrapplePull {

    private static final double UP_KEPT = 0.98;
    private static final double SIDE_KEPT = 0.91;
    private static final double GROUND = 0.6;
    /** The game tells a client no more than this, in blocks a tick, along each axis. */
    static final double FASTEST = 3.9;

    private GrapplePull() {
    }

    /** Ticks in the air: long enough to be coming down at the end, so that a ledge is reached from above. */
    static int ticks(Vec3 way, double gravity) {
        double flat = 7.0 + 0.45 * way.horizontalDistance();
        double lob = way.y > 0.0 ? 4.0 + 1.15 * Math.sqrt(2.0 * way.y / gravity) : 0.0;
        return (int) Math.ceil(Math.min(60.0, Math.max(flat, lob)));
    }

    /** The speed, in blocks a tick, that covers {@code way} in {@link #ticks}. */
    static Vec3 velocity(Vec3 way, double gravity, boolean onGround) {
        int ticks = ticks(way, gravity);
        double side = 1.0 + (onGround ? GROUND : 1.0) * SIDE_KEPT * (1.0 - Math.pow(SIDE_KEPT, ticks - 1)) / (1.0 - SIDE_KEPT);
        double fastestFall = gravity * UP_KEPT / (1.0 - UP_KEPT);
        double up = (way.y + fastestFall * ticks) * (1.0 - UP_KEPT) / (1.0 - Math.pow(UP_KEPT, ticks)) - fastestFall;
        return new Vec3(way.x / side, up, way.z / side);
    }

    /** Whether the game can tell a client of this speed. A long pull from the ground is too fast at first: that tick takes four tenths of it. */
    static boolean canBeSent(Vec3 speed) {
        return Math.max(Math.abs(speed.x), Math.max(Math.abs(speed.y), Math.abs(speed.z))) <= FASTEST;
    }

    static Vec3 asFastAsCanBeSent(Vec3 speed) {
        double most = Math.max(Math.abs(speed.x), Math.max(Math.abs(speed.y), Math.abs(speed.z)));
        return most <= FASTEST ? speed : speed.scale(FASTEST / most);
    }
}
