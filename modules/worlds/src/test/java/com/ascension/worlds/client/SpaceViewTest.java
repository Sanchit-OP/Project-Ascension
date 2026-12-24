package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpaceViewTest {

    private static final double RADIUS = 384.0;

    @Test
    void aWorldGrowsAllTheWayInAndIsNeverLost() {
        double before = 0.0;
        for (double distance = 60_000.0; distance > RADIUS; distance -= 50.0) {
            double shown = RADIUS / SpaceView.shownDistance(RADIUS, distance);
            assertTrue(shown > before, "nearer is larger, at " + distance);
            assertTrue(shown >= SpaceView.SMALLEST_HALF_ANGLE);
            assertTrue(shown >= RADIUS / distance);
            before = shown;
        }
    }

    @Test
    void closeByAWorldHasItsRealSize() {
        double approach = RADIUS * 1.4;
        assertEquals(approach, SpaceView.shownDistance(RADIUS, approach), 0.005 * approach);
    }

    @Test
    void noStarBesideAWorldAndAllOfThemFurtherOut() {
        double half = Math.toRadians(5);
        assertEquals(0.0F, SpaceView.starlight(0.0, half));
        assertEquals(0.0F, SpaceView.starlight(half, half));
        assertEquals(1.0F, SpaceView.starlight(half + Math.toRadians(8), half));
    }

    @Test
    void aNameShowsOnlyOnTheWorldLookedAt() {
        double half = Math.toRadians(1.2);
        assertEquals(1.0F, SpaceView.nameStrength(0.0, half));
        assertEquals(1.0F, SpaceView.nameStrength(half, half));
        assertEquals(0.0F, SpaceView.nameStrength(Math.toRadians(10), half));
    }

    @Test
    void aRimKeepsItsHueAtFullLight() {
        assertEquals(0xFF0000, SpaceView.bright(0x400000));
        assertEquals(0xFFFFFF, SpaceView.bright(0x808080));
        assertEquals(0, SpaceView.bright(0));
    }
}
