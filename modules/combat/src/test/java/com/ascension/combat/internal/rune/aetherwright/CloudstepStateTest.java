package com.ascension.combat.internal.rune.aetherwright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Cloudstep's rules: one extra jump an airtime, a bonus on landing, a rest after it (rune-system.md section 4.3). Pure logic (ADR-0008). */
class CloudstepStateTest {

    private static final long WINDOW = 40;
    private static final long COOLDOWN = 200;

    @Test
    void theExtraJumpIsSpentOncePerAirtime() {
        CloudstepState state = new CloudstepState();
        assertTrue(state.spend());
        assertFalse(state.spend(), "a second press in the same airtime does nothing");
        assertTrue(state.jumped());
    }

    @Test
    void landingGivesTheJumpBackAndEarnsTheBonus() {
        CloudstepState state = new CloudstepState();
        state.spend();
        assertTrue(state.land(100, WINDOW, COOLDOWN, true));
        assertFalse(state.jumped());
        assertTrue(state.active(100));
        assertTrue(state.active(139));
        assertFalse(state.active(140), "two seconds, and it is over");
        assertTrue(state.spend(), "a new airtime has a new extra jump");
    }

    @Test
    void landingWithoutHavingJumpedEarnsNothing() {
        CloudstepState state = new CloudstepState();
        assertFalse(state.land(100, WINDOW, COOLDOWN, true));
        assertFalse(state.active(100));
    }

    @Test
    void landingInWaterEndsTheAirtimeButEarnsNothing() {
        CloudstepState state = new CloudstepState();
        state.spend();
        assertFalse(state.land(100, WINDOW, COOLDOWN, false));
        assertFalse(state.jumped());
        assertFalse(state.active(100));
        assertTrue(state.spend());
    }

    @Test
    void jumpingOverAndOverEarnsTheBonusOnceInTheCooldown() {
        CloudstepState state = new CloudstepState();
        state.spend();
        assertTrue(state.land(100, WINDOW, COOLDOWN, true));

        state.spend();
        assertFalse(state.land(150, WINDOW, COOLDOWN, true), "still resting: the jump works, the bonus does not");
        assertFalse(state.active(150));

        state.spend();
        assertFalse(state.land(299, WINDOW, COOLDOWN, true), "ten seconds are counted from the landing that earned it");
        state.spend();
        assertTrue(state.land(300, WINDOW, COOLDOWN, true));
    }

    @Test
    void theRemainingShareFallsFromOneToZero() {
        CloudstepState state = new CloudstepState();
        state.spend();
        state.land(100, WINDOW, COOLDOWN, true);
        assertEquals(1.0, state.remaining(100), 1e-9);
        assertEquals(0.5, state.remaining(120), 1e-9);
        assertEquals(0.0, state.remaining(140), 1e-9);
        assertEquals(0.0, state.remaining(500), 1e-9, "long after, nothing is left");
    }

    @Test
    void theSpeedFadesInSteps() {
        assertEquals(20.0, CloudstepState.speedAt(20.0, 1.0, 2.0), 1e-9);
        assertEquals(10.0, CloudstepState.speedAt(20.0, 0.5, 2.0), 1e-9);
        assertEquals(0.0, CloudstepState.speedAt(20.0, 0.0, 2.0), 1e-9);
        assertEquals(18.0, CloudstepState.speedAt(20.0, 0.9, 2.0), 1e-9, "rounded to a step, so it is rewritten about ten times, not forty");
        assertEquals(20.0, CloudstepState.speedAt(20.0, 7.0, 2.0), 1e-9, "never above the peak");
        assertEquals(0.0, CloudstepState.speedAt(20.0, -1.0, 2.0), 1e-9, "never below nothing");
    }

    @Test
    void theCheckHasNothingToDoWhileTheStateIsIdle() {
        CloudstepState state = new CloudstepState();
        assertFalse(state.busy(0));
        state.spend();
        assertTrue(state.busy(0), "mid-airtime");
        state.land(10, WINDOW, COOLDOWN, true);
        assertTrue(state.busy(20), "mid-bonus");
        assertFalse(state.busy(60), "bonus over, nothing applied");
        state.applied(4.0);
        assertTrue(state.busy(60), "a speed still on the modifier has to be wound down");
        state.applied(0.0);
        assertFalse(state.busy(60));
    }

    @Test
    void clearingStopsTheBonusButKeepsTheRest() {
        CloudstepState state = new CloudstepState();
        state.spend();
        state.land(100, WINDOW, COOLDOWN, true);
        state.applied(12.0);
        state.clear();
        assertFalse(state.active(101));
        assertEquals(0.0, state.appliedSpeed());
        assertEquals(300, state.cooldownUntil(), "swapping the rune out does not reset the cooldown");
    }
}
