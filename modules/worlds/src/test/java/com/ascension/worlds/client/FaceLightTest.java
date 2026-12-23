package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertEquals(128, red(full, SIZE / 2, SIZE / 2), 1);

        int[] half = lit(new DiscLight(1, 0, 0), null);
        assertTrue(red(half, SIZE - 2, SIZE / 2) > 110);
        assertEquals(Math.round(128 * SkyBodyGeometry.NIGHT_SIDE), red(half, 2, SIZE / 2));
    }

    @Test
    void theTopOfThePictureIsTheTopOfTheDisc() {
        int[] fromAbove = lit(new DiscLight(0, 1, 0), null);
        assertTrue(red(fromAbove, SIZE / 2, 1) > red(fromAbove, SIZE / 2, SIZE - 2));
    }

    @Test
    void itsOwnLightShowsWhereTheSunIsNot() {
        int[] lava = {0xFF0000FF};
        int[] night = lit(new DiscLight(0, 0, -1), lava);
        int[] day = lit(new DiscLight(0, 0, 1), lava);
        int own = 255;
        assertEquals(Math.min(255, Math.round(128 * SkyBodyGeometry.NIGHT_SIDE + own)), red(night, SIZE / 2, SIZE / 2), 1);
        assertEquals(Math.round(128 + own * (1.0 - FaceLight.EMISSIVE_DAY_DIMMING)), red(day, SIZE / 2, SIZE / 2), 1);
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
        int[] out = new int[SIZE * SIZE];
        FaceLight.light(new int[] {GREY}, 1, glow, 1, light, out, SIZE);
        return out;
    }

    private static int red(int[] picture, int x, int y) {
        return picture[y * SIZE + x] & 0xFF;
    }
}
