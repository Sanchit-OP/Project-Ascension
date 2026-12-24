package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class FightTest {

    @Test
    void whoDidWhatAndForHowLong() {
        Fight fight = new Fight("minecraft:warden", "minecraft:overworld", 10, -20, 2000, 100);
        fight.hit("A", 500, 1500, 100);
        fight.hit("B", 1000, 500, 160);
        fight.playerDied("minecraft:the_nether");
        fight.playerDied("minecraft:overworld");
        fight.hit("A", 500, 0, 190);
        Map<String, Object> map = fight.toMap(true);
        assertEquals(90.0, map.get("s"));
        assertEquals(2000L, map.get("damage"));
        assertEquals(Map.of("A", 1000L, "B", 1000L), map.get("by"));
        assertEquals(1, map.get("deaths"));
        assertFalse(map.containsKey("left"));
    }

    @Test
    void theLastBlowCountsForWhatWasLeft() {
        Fight fight = new Fight("minecraft:warden", "minecraft:overworld", 0, 0, 800, 0);
        fight.hit("A", 300, 500, 1);
        fight.hit("A", 100000, 0, 2);
        assertEquals(800L, fight.toMap(true).get("damage"));
    }

    @Test
    void aFightNobodyGoesOnWithIsOver() {
        Fight fight = new Fight("minecraft:wither", "minecraft:overworld", 0, 0, 400, 0);
        fight.hit("A", 100, 300, 10);
        assertFalse(fight.isOver(100));
        assertTrue(fight.isOver(131));
        assertEquals(0.75, fight.toMap(false).get("left"));
    }
}
