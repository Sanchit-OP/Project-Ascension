package com.ascension.combat.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RestClockTest {

    private static float share(int gone, int length) {
        return Math.max(0, 1 - gone / (float) length);
    }

    @Test
    void tellsTheSecondsOfARestItIsNotToldTheLengthOf() {
        RestClock clock = new RestClock();
        assertEquals(0, clock.seconds(share(0, 600), 100));
        assertEquals(30, clock.seconds(share(1, 600), 101));
        for (int gone = 2; gone < 600; gone++) {
            assertEquals((int) Math.ceil((600 - gone) / 20.0), clock.seconds(share(gone, 600), 100 + gone), 1);
        }
        assertEquals(0, clock.seconds(0, 700));
    }

    @Test
    void aSecondRestOfAnotherLengthStartsAfresh() {
        RestClock clock = new RestClock();
        clock.seconds(share(0, 600), 0);
        clock.seconds(share(100, 600), 100);
        clock.seconds(0, 600);
        clock.seconds(share(0, 200), 700);
        assertEquals(10, clock.seconds(share(1, 200), 701));
    }

    @Test
    void itMayBeSeenFirstInTheMiddleOfARest() {
        RestClock clock = new RestClock();
        assertEquals(0, clock.seconds(share(200, 400), 50));
        assertEquals(9, clock.seconds(share(230, 400), 80), 1);
    }
}
