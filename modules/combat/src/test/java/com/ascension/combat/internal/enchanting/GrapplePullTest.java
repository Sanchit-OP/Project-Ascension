package com.ascension.combat.internal.enchanting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GrapplePullTest {

    private static final double EARTH = 0.08;
    private static final double MOON = 0.08 / 6.0;

    /** The game's own steps for somebody in the air: gives the way gone, and the speed at the end. */
    private static Vec3[] fly(Vec3 speed, double gravity, boolean onGround, int ticks) {
        Vec3 at = Vec3.ZERO;
        for (int tick = 0; tick < ticks; tick++) {
            at = at.add(speed);
            double side = 0.91 * (onGround && tick == 0 ? 0.6 : 1.0);
            speed = new Vec3(speed.x * side, (speed.y - gravity) * 0.98, speed.z * side);
        }
        return new Vec3[] {at, speed};
    }

    @Test
    void whoeverIsPulledArrivesWhereTheHookBit() {
        for (double gravity : new double[] {EARTH, MOON}) {
            for (boolean onGround : new boolean[] {true, false}) {
                for (Vec3 way : new Vec3[] {new Vec3(0, 8, 9), new Vec3(-12, 2, 5), new Vec3(3, -6, 20), new Vec3(0, 20, 1), new Vec3(18, 0, -18)}) {
                    Vec3[] end = fly(GrapplePull.velocity(way, gravity, onGround), gravity, onGround, GrapplePull.ticks(way, gravity));
                    assertEquals(0.0, end[0].distanceTo(way), 1.0e-6, way + " at gravity " + gravity);
                    assertTrue(end[1].y < 0.0 || GrapplePull.ticks(way, gravity) == 60 || gravity == MOON, "coming down at the end of " + way);
                }
            }
        }
    }

    @Test
    void nobodyIsThrownFasterThanTheServerAllows() {
        assertTrue(GrapplePull.velocity(new Vec3(28, 4, 0), EARTH, true).length() < 5.0);
    }
}
