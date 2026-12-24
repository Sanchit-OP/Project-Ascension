package com.ascension.combat.client.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The light of a weapon that has just struck: up in a tenth of a second, down in two, and never a jump. */
class WeaponWakeTest {

    private static final float EPS = 1e-4f;

    @Test
    void risesAndDiesDown() {
        assertEquals(0.0f, WeaponWake.light(0.0f, 0.0f), EPS);
        assertEquals(1.0f, WeaponWake.light(WeaponWake.RISE, 0.0f), EPS);
        assertEquals(0.5f, WeaponWake.light(WeaponWake.RISE + WeaponWake.FALL / 2, 0.0f), EPS);
        assertEquals(0.0f, WeaponWake.light(WeaponWake.RISE + WeaponWake.FALL, 0.0f), EPS);
        assertEquals(0.0f, WeaponWake.light(500.0f, 0.0f), EPS);
    }

    @Test
    void aBlowThatFollowsTakesItUpFromWhereItStands() {
        float from = 0.0f;
        float before = 0.0f;
        for (int blow = 0; blow < 6; blow++) {                       // one every half second, looked at 200 times a second
            for (float t = 0.0f; t < 10.0f; t += 0.1f) {
                float now = WeaponWake.light(t, from);
                assertTrue(Math.abs(now - before) < 0.09f, "a jump from " + before + " to " + now);
                before = now;
            }
            from = WeaponWake.light(10.0f, from);
        }
    }

    @Test
    void aMissingTickBeforeTheBlowIsNoTrouble() {
        assertEquals(0.3f, WeaponWake.light(-0.5f, 0.3f), EPS);
    }
}
