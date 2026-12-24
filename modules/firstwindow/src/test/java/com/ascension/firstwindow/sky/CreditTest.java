package com.ascension.firstwindow.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CreditTest {
    @Test
    void theLogoComesStandsAndLeavesByItself() {
        assertEquals(0, Frame.credit(0, 0));
        assertEquals(1, Frame.credit(1.1, 0));
        assertEquals(1, Frame.credit(2.9, 0));
        assertEquals(0, Frame.credit(3.7, 0));
    }

    @Test
    void itLeavesWhenLoadingEndsFirst() {
        assertTrue(Frame.credit(1.8, 0.3) < 1);
        assertEquals(0, Frame.credit(2.1, 0.6));
    }

    @Test
    void itNeverJumps() {
        for (double since = 0; since < 5; since += 0.01) {
            assertTrue(Math.abs(Frame.credit(since + 0.01, 0) - Frame.credit(since, 0)) < 0.05);
        }
        for (double over = 0; over < 1; over += 0.01) {
            assertTrue(Math.abs(Frame.credit(1.5 + over + 0.01, over + 0.01) - Frame.credit(1.5 + over, over)) < 0.05);
        }
    }
}
