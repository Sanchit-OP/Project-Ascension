package com.ascension.compat.sable.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ascension.compat.sable.internal.CrewFollow.Verdict;
import org.junit.jupiter.api.Test;

class CrewFollowTest {

    @Test
    void theCrewWaitsWhileTheShipIsNewlyThere() {
        assertEquals(Verdict.WAIT, CrewFollow.decide(0, 0));
        assertEquals(Verdict.WAIT, CrewFollow.decide(CrewFollow.CONFIRM_TICKS - 1, 5));
    }

    @Test
    void theCrewComesOnceTheShipHasHeld() {
        assertEquals(Verdict.BRING, CrewFollow.decide(CrewFollow.CONFIRM_TICKS, 12));
        assertEquals(Verdict.BRING, CrewFollow.decide(CrewFollow.CONFIRM_TICKS + 30, 40));
    }

    @Test
    void aShipThatNeverHoldsDoesNotKeepTheCrewWaitingForever() {
        assertEquals(Verdict.WAIT, CrewFollow.decide(0, CrewFollow.GIVE_UP_TICKS - 1));
        assertEquals(Verdict.BRING_UNCONFIRMED, CrewFollow.decide(0, CrewFollow.GIVE_UP_TICKS));
        assertEquals(Verdict.BRING_UNCONFIRMED, CrewFollow.decide(3, CrewFollow.GIVE_UP_TICKS + 100));
    }

    @Test
    void aShipThatHeldIsBroughtEvenAfterTheGiveUpTime() {
        assertEquals(Verdict.BRING, CrewFollow.decide(CrewFollow.CONFIRM_TICKS, CrewFollow.GIVE_UP_TICKS + 1));
    }

    @Test
    void theCountRunsOnlyWhileTheShipIsThere() {
        int count = 0;
        for (int tick = 0; tick < 4; tick++) {
            count = CrewFollow.seen(count, true);
        }
        assertEquals(4, count);
        assertEquals(0, CrewFollow.seen(count, false));
        assertEquals(1, CrewFollow.seen(0, true));
    }
}
