package com.ascension.firstwindow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PaceTest {
    private static Pace pace() {
        return new Pace(Map.of("mods", 2000L, "game", 6000L), 10_000);
    }

    @Test
    void aLaunchLikeTheLastOneMovesAtItsSpeed() {
        Pace pace = pace();
        assertEquals(0.1, pace.at(1000), 1e-9);
        pace.reached("mods", 2000);
        assertEquals(0.2, pace.at(2000), 1e-9);
        assertEquals(0.4, pace.at(4000), 1e-9);
    }

    @Test
    void aStuckLaunchNeverPassesTheNextMilestone() {
        Pace pace = pace();
        assertTrue(pace.at(3_000) < 0.2);
        assertTrue(pace.at(600_000) <= 0.2);
        pace.reached("mods", 600_000);
        assertTrue(pace.at(3_000_000) <= 0.6);
    }

    @Test
    void aFasterLaunchJumpsAheadAtAMilestoneAndNeverBack() {
        Pace pace = pace();
        pace.reached("game", 1000);
        assertEquals(0.6, pace.at(1000), 1e-9);
        pace.reached("mods", 1100);
        assertTrue(pace.at(1100) >= 0.6);
    }

    @Test
    void whatOneLaunchWritesTheNextReads() {
        Pace first = pace();
        first.reached("Discovering mod files", 500);
        first.reached("Loading mods", 1500);
        Pace second = Pace.read(first.lines(3000), List.of());
        second.reached("Loading mods", 1500);
        assertEquals(0.5, second.at(1500), 1e-9);
    }

    @Test
    void rubbishFallsBackToTheBuiltInNumbers() {
        List<String> builtIn = List.of("1000 Loading mods", "4000 total");
        for (List<String> bad : List.of(List.<String>of(), List.of("hello"), List.of("-5 total"), List.of("99999999999 total"),
                List.of("0 total"))) {
            assertEquals(0.125, Pace.read(bad, builtIn).at(500), 1e-9);
        }
    }

    @Test
    void theShareStaysBetweenZeroAndOne() {
        Pace nothing = new Pace(Map.of(), 0);
        assertTrue(nothing.at(0) >= 0 && nothing.at(1_000_000) <= 1);
        assertTrue(pace().at(-50) >= 0);
    }
}
