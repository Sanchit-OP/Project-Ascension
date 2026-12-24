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
    void aBossLosesAPartOfItsHealthAndAMobFiveBlows() {
        assertEquals(400.0f, UltimateRules.damage(true, 5000.0f, 30.0, 1.0f), 0.01f);
        assertEquals(150.0f, UltimateRules.damage(false, 5000.0f, 30.0, 1.0f), 0.01f);
        assertEquals(75.0f, UltimateRules.damage(false, 20.0f, 30.0, 0.5f), 0.01f);
    }

    @Test
    void aPlayerNeverLosesMoreThanThreeTenths() {
        assertEquals(6.0f, UltimateRules.againstPlayer(150.0f, 20.0f, 1.0f), 0.001f);
        assertEquals(0.75f, UltimateRules.againstPlayer(150.0f, 20.0f, 0.125f), 0.001f);
    }
}
