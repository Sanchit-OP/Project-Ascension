package com.ascension.firstwindow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.firstwindow.Launches.Rules;
import com.ascension.firstwindow.Launches.Rules.Note;
import java.util.List;
import org.junit.jupiter.api.Test;

class LaunchesTest {
    @Test
    void theFirstLaunchAndACleanOneUseOurWindow() {
        assertFalse(Rules.read(List.of(), "1").standAside());
    }

    @Test
    void oneCrashStandsAsideOnceThenTriesAgain() {
        Note crashed = new Note(1, false, "1");
        assertTrue(crashed.standAside());
        assertFalse(new Note(1, true, "1").standAside());
    }

    @Test
    void twoCrashesInARowStayAside() {
        assertTrue(new Note(2, false, "1").standAside());
        assertTrue(new Note(2, true, "1").standAside());
    }

    @Test
    void aNoteSurvivesTheFileAndAnotherVersionStartsAfresh() {
        Note note = new Note(2, true, "1");
        assertEquals(note, Rules.read(note.lines(), "1"));
        assertFalse(Rules.read(note.lines(), "2").standAside());
    }

    @Test
    void aDamagedNoteIsNoCrash() {
        assertFalse(Rules.read(List.of("crashes=lots", "version=1"), "1").standAside());
        assertFalse(Rules.read(List.of("\u0000\u0000"), "1").standAside());
    }

    @Test
    void onlyThePlayersOwnNoSwitchesUsOff() {
        assertTrue(Rules.switchedOff(List.of("#comment", "ourScreens = false")));
        assertFalse(Rules.switchedOff(List.of("ourScreens = true")));
        assertFalse(Rules.switchedOff(List.of("#ourScreens = false")));
        assertFalse(Rules.switchedOff(List.of()));
    }

    @Test
    void bothSpellingsOfALauncherArgumentAreRead() {
        String[] arguments = {"--width", "1280", "--height=720", "--earlywindow.maximized", "--fml.mcVersion"};
        assertEquals(1280, Arguments.number(arguments, "width", 854));
        assertEquals(720, Arguments.number(arguments, "height", 480));
        assertEquals("none", Arguments.text(arguments, "fml.mcVersion", "none"));
        assertTrue(Arguments.has(arguments, "earlywindow.maximized"));
        assertEquals(854, Arguments.number(new String[] {"--width", "-3"}, "width", 854));
    }
}
