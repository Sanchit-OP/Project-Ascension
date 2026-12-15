package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpaceChartMathTest {

    private static final float EPS = 0.001F;

    private static float[] at(double dx, double dz, float yaw, float range, float radius) {
        float[] out = new float[3];
        SpaceChartMath.place(dx, dz, yaw, range, radius, out);
        return out;
    }

    @Test
    void aWorldStraightAheadIsAtTheTop() {
        // yaw 0 faces +Z.
        float[] p = at(0, 500, 0, 1000, 40);
        assertEquals(0.0F, p[0], EPS);
        assertEquals(-20.0F, p[1], EPS);
        assertEquals(0.0F, p[2]);
    }

    @Test
    void aWorldOnTheRightIsOnTheRightWhicheverWayYouFace() {
        // Facing +Z (yaw 0) the right hand is -X.
        float[] p = at(-500, 0, 0, 1000, 40);
        assertEquals(20.0F, p[0], EPS);
        assertEquals(0.0F, p[1], EPS);
        // Turn a quarter to the right (yaw 90 faces -X, west): the same world is now dead ahead.
        float[] q = at(-500, 0, 90, 1000, 40);
        assertEquals(0.0F, q[0], EPS);
        assertEquals(-20.0F, q[1], EPS);
    }

    @Test
    void aWorldBehindIsAtTheBottom() {
        float[] p = at(0, -1000, 0, 1000, 40);
        assertEquals(0.0F, p[0], EPS);
        assertEquals(40.0F, p[1], EPS);
        assertEquals(0.0F, p[2]);
    }

    @Test
    void aWorldBeyondTheRangeIsPutOnTheRimAndSaysSo() {
        float[] p = at(0, 5000, 0, 1000, 40);
        assertEquals(0.0F, p[0], EPS);
        assertEquals(-40.0F, p[1], EPS);
        assertEquals(1.0F, p[2]);
        // In a slanting direction the rim point keeps the bearing.
        float[] s = at(-3000, 4000, 0, 1000, 50);
        assertEquals(30.0F, s[0], 0.01F);
        assertEquals(-40.0F, s[1], 0.01F);
        assertEquals(1.0F, s[2]);
    }

    @Test
    void aWorldExactlyOnTheRangeIsNotClamped() {
        assertEquals(0.0F, at(0, 1000, 0, 1000, 40)[2]);
    }

    @Test
    void theNearestWorldIsDrawnTwoThirdsOfTheWayOut() {
        float range = SpaceChartMath.range(3300);
        float[] p = at(0, 3300, 0, range, 40);
        assertEquals(-0.66F * 40, p[1], 0.05F);
    }

    @Test
    void theRangeNeverShrinksBelowTheMinimum() {
        assertEquals(SpaceChartMath.MIN_RANGE, SpaceChartMath.range(0));
        assertEquals(SpaceChartMath.MIN_RANGE, SpaceChartMath.range(100));
        assertTrue(SpaceChartMath.range(10_000) > 10_000);
    }

    @Test
    void theEdgeIsMeasuredFromTheApproachShellAndNeverNegative() {
        assertEquals(3680.0, SpaceChartMath.edgeDistance(4000, 0, 320), 1e-9);
        assertEquals(0.0, SpaceChartMath.edgeDistance(100, 0, 320), 1e-9);
    }

    @Test
    void theNearestWorldIsFoundByItsEdge() {
        // Earth at the origin with a shell of 512; the Moon at 4000 with 320.
        double[] x = {0, 4000};
        double[] z = {0, 0};
        double[] approach = {512, 320};
        // At 3,000 along: Earth's edge is 2,488 away, the Moon's 680.
        assertEquals(1, SpaceChartMath.nearest(x, z, approach, 2, 3000, 0));
        // At 1,000 along: Earth's edge is 488, the Moon's 2,680.
        assertEquals(0, SpaceChartMath.nearest(x, z, approach, 2, 1000, 0));
        assertEquals(-1, SpaceChartMath.nearest(x, z, approach, 0, 0, 0));
    }

    @Test
    void northIsOnTheRimAndTurnsWithTheHead() {
        float[] out = new float[3];
        // Facing +Z, north (-Z) is behind: the bottom.
        SpaceChartMath.north(0, 40, out);
        assertEquals(0.0F, out[0], EPS);
        assertEquals(40.0F, out[1], EPS);
        // Facing north (yaw 180), north is ahead: the top.
        SpaceChartMath.north(180, 40, out);
        assertEquals(0.0F, out[0], 0.01F);
        assertEquals(-40.0F, out[1], 0.01F);
    }
}
