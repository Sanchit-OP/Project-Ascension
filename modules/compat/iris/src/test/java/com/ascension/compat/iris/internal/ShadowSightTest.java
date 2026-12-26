package com.ascension.compat.iris.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShadowSightTest {

    private static final long GOOD_FOR = 16_666_666L;

    private static ShadowSight at(double milliseconds, double x, double y, double z, double turned) {
        double angle = Math.toRadians(turned);
        return ShadowSight.at((long) (milliseconds * 1_000_000.0), x, y, z, 2.0f, (float) Math.sin(angle), 0.0f, (float) Math.cos(angle));
    }

    @Test
    void aMapServesUntilItIsTooOld() {
        ShadowSight drawn = at(0.0, 10.5, 64.0, -3.0, 0.0);
        assertTrue(drawn.serves(at(8.0, 10.6, 64.0, -3.1, 1.0), GOOD_FOR));
        assertFalse(drawn.serves(at(17.0, 10.6, 64.0, -3.1, 1.0), GOOD_FOR));
        assertFalse(drawn.serves(at(1.0, 10.6, 64.0, -3.1, 1.0), 0L));
    }

    @Test
    void aStepOnTheGridOrATurnAsksForANewOne() {
        ShadowSight drawn = at(0.0, 11.9, 64.0, -3.9, 0.0);
        assertFalse(drawn.serves(at(5.0, 12.1, 64.0, -3.9, 0.0), GOOD_FOR));
        assertFalse(drawn.serves(at(5.0, 11.9, 64.0, -4.1, 0.0), GOOD_FOR));
        assertFalse(drawn.serves(at(5.0, 11.9, 66.0, -3.9, 0.0), GOOD_FOR));
        assertFalse(drawn.serves(at(5.0, 11.9, 64.0, -3.9, 6.0), GOOD_FOR));
        assertTrue(drawn.serves(at(5.0, 11.9, 64.0, -3.9, 4.0), GOOD_FOR));
    }

    /** What Iris moves the map by is {@code (float) position % grid}; the map is right where that and our grid point go together. */
    @Test
    void theGridIsTheOneThatIrisUses() {
        for (double x = -9.03; x < 9.0; x += 0.17) {
            long point = at(0.0, x, 0.0, 0.0, 0.0).gridX();
            assertEquals(x, point * 2.0 + (float) x % 2.0f, 1.0e-5);
        }
    }
}
