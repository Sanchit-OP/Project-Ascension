package com.ascension.compat.sable.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GravitySignalTest {

    private static final double MOON = 0.2;

    @Test
    void earthPassesASignalOnUnchanged() {
        for (int signal = 0; signal <= 15; signal++) {
            assertEquals(signal, GravitySignal.scaled(signal, 1.0, 0));
        }
    }

    @Test
    void theMoonPassesOnAFifth() {
        assertEquals(3, GravitySignal.scaled(15, MOON, 0));
        assertEquals(2, GravitySignal.scaled(10, MOON, 0));
    }

    @Test
    void aSignalNeverGoesOutWhereAnythingPulls() {
        assertEquals(1, GravitySignal.scaled(1, MOON, 0));
    }

    @Test
    void spacePassesOnNothingButTheFloor() {
        assertEquals(0, GravitySignal.scaled(15, 0.0, 0));
        assertEquals(2, GravitySignal.scaled(15, 0.0, 2));
    }

    @Test
    void aLeverThatIsOffStaysOff() {
        assertEquals(0, GravitySignal.scaled(0, 1.0, 3));
        assertEquals(0, GravitySignal.scaled(0, 0.0, 3));
    }

    @Test
    void aHeavierWorldDoesNotGoOverRedstonesMost() {
        assertEquals(15, GravitySignal.scaled(12, 2.0, 0));
    }
}
