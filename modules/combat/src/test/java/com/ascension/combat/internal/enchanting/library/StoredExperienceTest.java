package com.ascension.combat.internal.enchanting.library;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StoredExperienceTest {

    @Test
    void theSumsAreTheGamesOwn() {
        long points = 0;
        for (int level = 0; level < 400; level++) {
            assertEquals(points, StoredExperience.pointsAt(level), "level " + level);
            assertEquals(level, StoredExperience.levelOf(points), "exactly at " + level);
            assertEquals(level, StoredExperience.levelOf(points + StoredExperience.toNext(level) - 1), "just below " + (level + 1));
            points += StoredExperience.toNext(level);
        }
        assertEquals(1395, StoredExperience.pointsAt(30));
    }

    @Test
    void inAndOutLosesNothing() {
        for (int level = 0; level < 120; level++) {
            for (int part = 0; part < StoredExperience.toNext(level); part++) {
                assertEquals(StoredExperience.pointsAt(level) + part, StoredExperience.pointsOf(level, (float) part / StoredExperience.toNext(level)));
            }
        }
    }

    @Test
    void theMostFitsTwoHalvesOfFifteenBits() {
        int most = StoredExperience.MOST;
        assertEquals(most, (most >> 15) << 15 | (most & 0x7FFF));
        assertEquals(true, (most >> 15) <= Short.MAX_VALUE && StoredExperience.levelOf(most) > 11_000);
    }
}
