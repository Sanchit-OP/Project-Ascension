package com.ascension.combat.internal.ultimate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class UltimateRulesTest {

    @Test
    void fillsOnlyWhileFightingAndNotWhileResting() {
        assertEquals(11, UltimateRules.filled(10, 0, true));
        assertEquals(10, UltimateRules.filled(10, 0, false));
        assertEquals(10, UltimateRules.filled(10, 1, true));
        assertEquals(UltimateRules.FULL, UltimateRules.filled(UltimateRules.FULL, 0, true));
    }

    @Test
    void eachAfterTheFirstIsHalfTheLast() {
        assertEquals(1.0f, UltimateRules.share(0));
        assertEquals(0.5f, UltimateRules.share(1));
        assertEquals(0.25f, UltimateRules.share(2));
    }

    @Test
    void eachIsWorthOneNumberOfThePlayersOwn() {
        UltimateRules.Stats late = new UltimateRules.Stats(60.0, 25.0, 55.0, 200.0, 120.0);
        assertEquals(720.0f, UltimateRules.damage(UltimateMove.LAST_WORD, late), 0.01f);
        assertEquals(555.0f, UltimateRules.damage(UltimateMove.NOBODY_SAW, late), 0.01f);
        assertEquals(545.0f, UltimateRules.damage(UltimateMove.FALLING_SKY, late), 0.01f);
        assertEquals(420.0f, UltimateRules.damage(UltimateMove.HOLD_HERE, late), 0.01f);
    }

    @Test
    void withNothingOnOnlyFallingSkyAndTheWallAreWorthAnything() {
        UltimateRules.Stats bare = new UltimateRules.Stats(1.0, 0.0, 0.0, 20.0, 0.0);
        assertEquals(12.0f, UltimateRules.damage(UltimateMove.LAST_WORD, bare), 0.01f);
        assertEquals(8.0f, UltimateRules.damage(UltimateMove.NOBODY_SAW, bare), 0.01f);
        assertEquals(50.0f, UltimateRules.damage(UltimateMove.FALLING_SKY, bare), 0.01f);
        assertEquals(30.0f, UltimateRules.damage(UltimateMove.HOLD_HERE, bare), 0.01f);
    }

    @Test
    void aPlayerNeverLosesMoreThanThreeTenths() {
        assertEquals(6.0f, UltimateRules.againstPlayer(150.0f, 20.0f, 1.0f), 0.001f);
        assertEquals(0.75f, UltimateRules.againstPlayer(150.0f, 20.0f, 0.125f), 0.001f);
    }
}
