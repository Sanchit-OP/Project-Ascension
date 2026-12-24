package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PingMeterTest {

    /** The game's own sum, as in ServerCommonPacketListenerImpl.handleKeepAlive. */
    private static int mix(int average, int took) {
        return (average * 3 + took) / 4;
    }

    @Test
    void theJumpsTheAverageHidesAreFound() {
        PingMeter meter = new PingMeter();
        int average = 40;
        meter.see(average);
        for (int took : new int[] {240, 40, 240, 40}) {
            average = mix(average, took);
            meter.see(average);
            meter.see(average);
        }
        Map<String, Object> seen = meter.take();
        assertEquals(140, ((Number) seen.get("avg")).intValue(), 4);
        assertEquals(240, ((Number) seen.get("max")).intValue(), 4);
        assertEquals(40, ((Number) seen.get("min")).intValue(), 4);
        assertEquals(200, ((Number) seen.get("jump")).intValue(), 6);
    }

    @Test
    void aSteadyLineHasNoJumps() {
        PingMeter meter = new PingMeter();
        for (int i = 0; i < 60; i++) {
            meter.see(35);
        }
        Map<String, Object> seen = meter.take();
        assertEquals(35, ((Number) seen.get("avg")).intValue());
        assertFalse(seen.containsKey("jump"));
    }

    @Test
    void eachMinuteBeginsAfreshButRemembersTheLastAnswer() {
        PingMeter meter = new PingMeter();
        meter.see(100);
        meter.see(mix(100, 200));
        meter.take();
        assertEquals(125, ((Number) meter.take().get("avg")).intValue(), "nothing new: the game's own average");
        meter.see(mix(125, 60));
        assertTrue(((Number) meter.take().get("jump")).intValue() > 130, "from 200 to 60");
    }
}
