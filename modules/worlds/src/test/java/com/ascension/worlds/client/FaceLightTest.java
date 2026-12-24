package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.worlds.client.FaceLight.DiscLight;
import org.junit.jupiter.api.Test;

class FaceLightTest {

    private static final int SIZE = 32;
    private static final int GREY = 0xFF808080;

    @Test
    void agreesWithTheSpheresOwnGeometry() {
        double[] direction = SkyBodyGeometry.direction(170, 48);
        double[][] basis = SkyBodyGeometry.basis(direction);
        for (double time = 0.0; time < 1.0; time += 0.07) {
            double[] sun = SkyBodyGeometry.sunDirection(time);
            DiscLight light = DiscLight.of(direction, basis[0], basis[1], sun);
            for (double u = -0.7; u <= 0.7; u += 0.35) {
                for (double v = -0.7; v <= 0.7; v += 0.35) {
                    assertEquals(SkyBodyGeometry.daylight(u, v, direction, basis[0], basis[1], sun),
                            FaceLight.daylight(u, v, light), 1.0e-6);
                }
            }
        }
    }

    @Test
    void aFullFaceIsBrightInTheMiddleAndSunlitFromTheRightIsDarkOnTheLeft() {
        int[] full = lit(new DiscLight(0, 0, 1), null);
        assertTrue(red(full, SIZE / 2, SIZE / 2) > 128);

        int[] half = lit(new DiscLight(1, 0, 0), null);
        assertTrue(red(half, SIZE - 2, SIZE / 2) > 110);
        assertTrue(red(half, 2, SIZE / 2) < 25);
        assertTrue(red(half, 2, SIZE / 2) > 0, "the night side is dark, not a hole");
    }

    @Test
    void dayPassesIntoNightSoftly() {
        int[] half = lit(new DiscLight(1, 0, 0), null);
        for (int x = 1; x < SIZE; x++) {
            assertTrue(red(half, x, SIZE / 2) >= red(half, x - 1, SIZE / 2));
        }
    }

    @Test
    void airGlowsAlongTheLitEdgeAndNoRedLinePartsDayFromNight() {
        int blue = 0x6FB4FF;
        int[] bare = lit(new DiscLight(0.8F, 0, 0.6F), null);
        int[] airy = lit(new DiscLight(0.8F, 0, 0.6F), null, 0, blue);
        assertTrue(blue(airy, SIZE - 1, SIZE / 2) > blue(bare, SIZE - 1, SIZE / 2));
        int[] dusk = lit(new DiscLight(1, 0, 0), null, 0, blue);
        for (int x = 0; x < SIZE; x++) {
            assertTrue(red(dusk, x, SIZE / 2) <= blue(dusk, x, SIZE / 2));
        }
    }

    @Test
    void theTopOfThePictureIsTheTopOfTheDisc() {
        int[] fromAbove = lit(new DiscLight(0, 1, 0), null);
        assertTrue(red(fromAbove, SIZE / 2, 1) > red(fromAbove, SIZE / 2, SIZE - 2));
    }

    @Test
    void itsOwnLightShowsWhereTheSunIsNot() {
        int[] lava = {0xFF0000FF};
        int[] none = {0xFF000000};
        DiscLight night = new DiscLight(0, 0, -1);
        DiscLight day = new DiscLight(0, 0, 1);
        int middle = SIZE / 2;
        assertEquals(255, red(lit(night, lava), middle, middle), 1);
        assertEquals(red(lit(day, none), middle, middle), red(lit(day, lava), middle, middle), "lamps are out by day");
        assertTrue(red(lit(day, lava, 0.5F, FaceLight.NO_AIR), middle, middle) > red(lit(day, none), middle, middle));
    }

    @Test
    void aSmallerPictureKeepsTheLight() {
        int[] oneLamp = new int[16];
        oneLamp[5] = 0xFFFFFFFF;
        int[] small = FaceLight.smaller(oneLamp, 4, 2);
        assertEquals(4, small.length);
        assertEquals(255 * Math.pow(0.25, 1.0 / 2.2), small[0] & 0xFF, 1.5);
        assertEquals(0xFF000000, small[3]);
        assertSame(oneLamp, FaceLight.smaller(oneLamp, 4, 8));
    }

    @Test
    void everyTexelKeepsTheFacesAlphaSoNoPackDropsOne() {
        for (int texel : lit(new DiscLight(0.6F, 0, -0.8F), null)) {
            assertEquals(0xFF, texel >>> 24);
        }
    }

    @Test
    void isLitAfreshOnlyWhenTheLightHasMovedEnoughToSee() {
        DiscLight light = new DiscLight(0, 0, 1);
        assertTrue(light.near(new DiscLight(0.005F, 0, 1)));
        assertFalse(light.near(new DiscLight(0.02F, 0, 1)));
    }

    @Test
    void aGlowAddsTheSameLightWithNoFaintAlpha() {
        for (int alpha = 1; alpha < 256; alpha++) {
            int texel = FaceLight.glowTexel(alpha << 24 | 0xFF80FF);
            assertEquals(0xFF, texel >>> 24);
            assertEquals(alpha, texel & 0xFF);
            assertEquals(alpha * 128 / 255.0, texel >> 8 & 0xFF, 0.51);
        }
    }

    @Test
    void aTexelWithNoLightToAddIsLeftEmpty() {
        assertEquals(0, FaceLight.glowTexel(0x00FFFFFF));
        assertEquals(0, FaceLight.glowTexel(0xFF000000));
        assertEquals(0, FaceLight.glowTexel(0x01404040));
    }

    private static int[] lit(DiscLight light, int[] glow) {
        return lit(light, glow, 0, FaceLight.NO_AIR);
    }

    private static int[] lit(DiscLight light, int[] glow, float glowByDay, int air) {
        int[] out = new int[SIZE * SIZE];
        int[] row = new int[SIZE];
        for (int y = 0; y < SIZE; y++) {
            FaceLight.lightRow(new int[] {GREY}, 1, glow, 1, glowByDay, air, light, y, row);
            System.arraycopy(row, 0, out, y * SIZE, SIZE);
        }
        return out;
    }

    private static int blue(int[] picture, int x, int y) {
        return picture[y * SIZE + x] >> 16 & 0xFF;
    }

    private static int red(int[] picture, int x, int y) {
        return picture[y * SIZE + x] & 0xFF;
    }
}
