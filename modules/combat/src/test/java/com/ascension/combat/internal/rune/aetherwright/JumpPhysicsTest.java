package com.ascension.combat.internal.rune.aetherwright;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Jump heights as the game moves a player (Cloudstep: a jump that clears 2 blocks, a second that clears 3). Pure arithmetic (ADR-0008). */
class JumpPhysicsTest {

    @Test
    void anOrdinaryJumpTopsOutAtTheGamesOwnHeight() {
        assertEquals(1.2522, JumpPhysics.apex(JumpPhysics.VANILLA_PUSH), 0.001, "0.42 is the game's jump, 1.2522 blocks");
    }

    @Test
    void thePushForAHeightGoesThatHighAndNoHigher() {
        for (double height : new double[] {1.0, 1.2522, 2.0, 2.25, 3.25, 5.0}) {
            assertEquals(height, JumpPhysics.apex(JumpPhysics.pushForApex(height)), 0.0001, "height " + height);
        }
    }

    @Test
    void theGamesOwnJumpIsTheOneThatClearsOneBlock() {
        assertEquals(JumpPhysics.VANILLA_PUSH, JumpPhysics.pushToClear(1.0), 0.002);
    }

    @Test
    void aJumpThatClearsTwoBlocksTopsOutQuarterBlockAboveThem() {
        double push = JumpPhysics.pushToClear(2.0);
        assertEquals(2.25, JumpPhysics.apex(push), 0.001);
        assertTrue(push > 0.58 && push < 0.585, "about 0.583, got " + push);
    }

    @Test
    void aJumpThatClearsThreeBlocksIsStrongerStill() {
        double push = JumpPhysics.pushToClear(3.0);
        assertEquals(3.25, JumpPhysics.apex(push), 0.001);
        assertTrue(push > JumpPhysics.pushToClear(2.0), "the second jump is stronger than the first");
        assertTrue(push > 0.71 && push < 0.72, "about 0.715, got " + push);
    }

    @Test
    void aStrongerPushAlwaysGoesHigher() {
        double last = 0.0;
        for (double push = 0.1; push < 1.0; push += 0.05) {
            double now = JumpPhysics.apex(push);
            assertTrue(now > last, "push " + push);
            last = now;
        }
    }

    @Test
    void noPushGoesNowhere() {
        assertEquals(0.0, JumpPhysics.apex(0.0), 0.0);
        assertEquals(0.0, JumpPhysics.apex(-0.3), 0.0);
    }
}
