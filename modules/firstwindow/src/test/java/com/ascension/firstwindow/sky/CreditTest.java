package com.ascension.firstwindow.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CreditTest {
    @Test
    void theLogoComesStandsAndLeavesByItself() {
        assertEquals(0, Frame.credit(0, 0.4));
        assertEquals(1, Frame.credit(2, 0.4));
        assertEquals(0, Frame.credit(5, 0.4));
    }

    @Test
    void itIsGoneBeforeLoadingEndsHoweverShortThatWas() {
        for (double seconds = 0; seconds < 6; seconds += 0.1) {
            assertEquals(0, Frame.credit(seconds, 0.999));
        }
    }

    @Test
    void itNeverJumps() {
        for (double seconds = 0; seconds < 6; seconds += 0.01) {
            assertTrue(Math.abs(Frame.credit(seconds + 0.01, 0.5) - Frame.credit(seconds, 0.5)) < 0.05);
        }
        for (double progress = 0; progress < 1; progress += 0.001) {
            assertTrue(Math.abs(Frame.credit(2, progress + 0.001) - Frame.credit(2, progress)) < 0.05);
        }
    }
}
