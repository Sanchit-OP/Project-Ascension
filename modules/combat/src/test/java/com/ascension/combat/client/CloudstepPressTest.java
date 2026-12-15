package com.ascension.combat.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When a press of jump is Cloudstep's and when it is the ground jump's (2026-12-15: the ground jump used up the extra one). Pure logic (ADR-0008). */
class CloudstepPressTest {

    /** Ticks as the client's end-of-tick hook sees them: (jump key down, on the ground or somewhere that gives the jump back). */
    private static boolean tick(CloudstepPress press, boolean jumping, boolean grounded) {
        return press.tick(jumping, grounded);
    }

    @Test
    void theJumpFromTheGroundIsNotTheExtraJump() {
        CloudstepPress press = new CloudstepPress();
        assertFalse(tick(press, false, true), "standing");
        // The tick the key goes down: the player has already left the ground by the time the hook runs.
        assertFalse(tick(press, true, false), "the press that left the ground is the ground jump");
        assertFalse(tick(press, true, false), "still holding it");
    }

    @Test
    void aFreshPressInTheAirIsTheExtraJump() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, true, false);
        tick(press, true, false);
        tick(press, false, false);
        tick(press, false, false);
        assertTrue(tick(press, true, false), "released, then pressed again in the air");
    }

    @Test
    void theExtraJumpIsGivenOncePerAirtimeAndComesBackOnLanding() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, true, false);
        tick(press, false, false);
        assertTrue(tick(press, true, false));
        press.spend();
        tick(press, false, false);
        assertFalse(tick(press, true, false), "spent");
        tick(press, false, true);
        tick(press, true, false);
        tick(press, false, false);
        assertTrue(tick(press, true, false), "a new airtime has its own");
    }

    @Test
    void holdingTheKeyDownNeverCountsAsAPress() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, true, false);
        for (int i = 0; i < 20; i++) {
            assertFalse(tick(press, true, false), "tick " + i);
        }
    }

    @Test
    void aPressTheRuneRefusedDoesNotSpendTheJump() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, true, false);
        tick(press, false, false);
        assertTrue(tick(press, true, false), "the caller found a guard and never called spend");
        tick(press, false, false);
        assertTrue(tick(press, true, false), "so the next press is still the extra jump");
    }

    @Test
    void walkingOffALedgeWaitsOneTickBeforeAPressCounts() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        assertFalse(tick(press, true, false), "pressed on the very tick the ground went away");
        tick(press, false, false);
        assertTrue(tick(press, true, false));
    }

    @Test
    void waterAndLaddersGiveTheJumpBackToo() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, false, false);
        assertTrue(tick(press, true, false));
        press.spend();
        tick(press, false, true); // in water: grounded as far as the jump is concerned
        tick(press, false, false); // out of it
        assertTrue(tick(press, true, false), "after the water the extra jump is back");
    }

    @Test
    void forgettingEverythingOnLeavingTheWorld() {
        CloudstepPress press = new CloudstepPress();
        tick(press, false, true);
        tick(press, false, false);
        tick(press, true, false);
        press.spend();
        press.reset();
        tick(press, false, false);
        assertTrue(tick(press, true, false));
    }
}
