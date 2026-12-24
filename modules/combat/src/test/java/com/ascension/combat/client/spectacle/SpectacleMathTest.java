package com.ascension.combat.client.spectacle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpectacleMathTest {

    @Test
    void veinsSpreadAtOneFourEightAndThirteen() {
        int[] stacks = {0, 1, 3, 4, 7, 8, 12, 13, 400};
        int[] stages = {0, 1, 1, 2, 2, 3, 3, 4, 4};
        for (int i = 0; i < stacks.length; i++) {
            assertEquals(stages[i], SpectacleMath.veinStage(stacks[i]), stacks[i] + " stacks");
        }
    }

    @Test
    void theRingWiltsOnlyInItsLastSecondAndAHalf() {
        assertEquals(0.0f, SpectacleMath.wilt(100.0f));
        assertEquals(0.0f, SpectacleMath.wilt(30.0f));
        assertEquals(0.5f, SpectacleMath.wilt(15.0f), 1.0e-6f);
        assertEquals(1.0f, SpectacleMath.wilt(-3.0f));
    }

    @Test
    void aHarderHitIsABiggerBurstAndNeverAnEndlessOne() {
        assertEquals(5, SpectacleMath.branches(0.0f));
        assertEquals(14, SpectacleMath.branches(1.0f));
        assertEquals(14, SpectacleMath.branches(40.0f));
        assertTrue(SpectacleMath.branches(0.1f) > SpectacleMath.branches(0.01f));
        assertTrue(SpectacleMath.reach(0.5f, 2.0f) > SpectacleMath.reach(0.1f, 2.0f));
        assertTrue(SpectacleMath.reach(1.0f, 16.0f) <= 3.2f * 1.8f + 1.0e-4f);
    }

    @Test
    void theCameraNeverMovesMoreThanTwoDegreesAndComesBack() {
        for (float age = -2.0f; age < 40.0f; age += 0.1f) {
            float kick = SpectacleMath.kick(age);
            assertTrue(kick >= 0.0f && kick <= SpectacleMath.MAX_KICK_DEGREES, "at " + age);
        }
        assertEquals(0.0f, SpectacleMath.kick(8.0f));
    }

    @Test
    void theViewNarrowsAsTheVanillaBowDoesAndThenALittleMore() {
        assertEquals(0.0375f, SpectacleMath.vanillaNarrowing(10.0f), 1.0e-6f);
        assertEquals(0.15f, SpectacleMath.vanillaNarrowing(60.0f), 1.0e-6f);
        assertEquals(0.0f, SpectacleMath.huntNarrowing(20.0f, 35));
        assertEquals(0.07f, SpectacleMath.huntNarrowing(35.0f, 35), 1.0e-6f);
    }
}
