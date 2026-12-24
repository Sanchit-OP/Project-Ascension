package com.ascension.compat.sable.internal;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Sable's clock played through for half an hour of a good connection to a server that hiccups now and then, with our pull and without it. */
class ShipPaceTest {

    private static final int TICKS = 36_000;

    @AfterEach
    void usual() {
        ShipPace.setHeld(true);
    }

    @Test
    void shipsStandStillLessThanHalfAsOften() {
        ShipPace.setHeld(false);
        int before = ticksStoodStill();
        ShipPace.setHeld(true);
        int after = ticksStoodStill();
        assertTrue(before > 100, "Sable's own clock stops now and then, or this test plays nothing: " + before);
        assertTrue(after * 2 < before, after + " ticks stood still, " + before + " without the pull");
    }

    private static int ticksStoodStill() {
        Random random = new Random(7);
        double[] sent = new double[TICKS];
        double[] here = new double[TICKS];
        double hiccup = 0;
        for (int tick = 0; tick < TICKS; tick++) {
            hiccup = Math.max(hiccup - 50, random.nextInt(200) == 0 ? 50 + random.nextInt(150) : 0);
            sent[tick] = tick * 50.0 + hiccup + 5 * random.nextDouble();
            here[tick] = Math.max(tick == 0 ? 0 : here[tick - 1], sent[tick] - 8 * Math.log(1 - random.nextDouble()));
        }
        double clock = 0;
        double pace = 1;
        int newest = 0;
        int stood = 0;
        for (int tick = 1; tick < TICKS; tick++) {
            while (newest + 1 < TICKS && here[newest + 1] <= tick * 50.0 + 25) {
                newest++;
            }
            double before = clock;
            double between = newest == 0 ? 50 : sent[newest] - sent[newest - 1];
            pace += 0.05 * (50 / Math.max(1, between) - pace);
            clock = Math.clamp(ShipPace.held(clock + pace, newest), newest - 1.5, newest + 1.5);
            stood += clock - before < 0.15 ? 1 : 0;
        }
        return stood;
    }
}
