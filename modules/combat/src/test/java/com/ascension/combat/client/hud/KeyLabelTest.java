package com.ascension.combat.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KeyLabelTest {

    @Test
    void aShortNameStays() {
        assertEquals("Z", KeyLabel.brief("Z"));
        assertEquals("Z", KeyLabel.brief("z"));
        assertEquals("F12", KeyLabel.brief("F12"));
    }

    @Test
    void aLongNameIsItsInitials() {
        assertEquals("LS", KeyLabel.brief("Left Shift"));
        assertEquals("B4", KeyLabel.brief("Button 4"));
        assertEquals("K7", KeyLabel.brief("Keypad 7"));
    }

    @Test
    void oneLongWordIsCut() {
        assertEquals("Spa", KeyLabel.brief("Space"));
    }
}
