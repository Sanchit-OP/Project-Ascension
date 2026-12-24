package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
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
    void aWorldIsLeftOutOnlyWhenNoneOfItIsOnTheScreen() {
        Matrix4f view = new Matrix4f().perspective((float) Math.toRadians(70), 16.0F / 9.0F, 0.05F, 800.0F);
        double corner = Math.atan(Math.hypot(Math.tan(Math.toRadians(35)) * 16 / 9, Math.tan(Math.toRadians(35))));
        double half = Math.toRadians(10);
        assertTrue(SpaceView.inView(0.0, half, view));
        assertTrue(SpaceView.inView(corner + half, half, view), "its edge is in the corner of the screen");
        assertFalse(SpaceView.inView(Math.toRadians(90), half, view));
        assertTrue(SpaceView.inView(Math.PI / 2, Math.PI / 2, view), "right beside a world");
    }

    @Test
    void onlyTheClippingPlanesOfAProjectionChange() {
        Matrix4f bob = new Matrix4f().translate(0.02F, -0.05F, 0.0F).rotateZ(0.01F).rotateX(0.02F);
        Matrix4f near = new Matrix4f().perspective(1.2F, 1.78F, 0.05F, 800.0F).mul(bob);
        Matrix4f wanted = new Matrix4f().perspective(1.2F, 1.78F, 0.05F, 200_000.0F).mul(bob);
        assertTrue(wanted.equals(SpaceView.withFarPlane(near, 0.05F, 200_000.0F), 1.0e-5F));
    }

    @Test
    void aNameStandsUnderItsWorldOrOverItWhenTheHudIsThere() {
        assertEquals(225, SpaceView.nameTop(220, 120, 18, 260, 180, 9));
        assertEquals(77, SpaceView.nameTop(250, 100, 18, 260, 180, 9));
        assertEquals(153, SpaceView.nameTop(300, 178, 18, 260, 180, 9), "over the crosshair, not on it");
        assertEquals(155, SpaceView.nameTop(300, 178, 18, 260, 180, -1), "beside it there is nothing to keep clear of");
        assertEquals(242, SpaceView.nameTop(400, -50, 18, 260, 180, 9), "a world that fills the view");
    }

    @Test
    void aRimKeepsItsHueAtFullLight() {
        assertEquals(0xFF0000, SpaceView.bright(0x400000));
        assertEquals(0xFFFFFF, SpaceView.bright(0x808080));
        assertEquals(0, SpaceView.bright(0));
    }
}
