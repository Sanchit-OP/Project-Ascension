package com.ascension.combat.client.hud;

import java.util.Locale;

/** A key's name as it fits on a chip of the HUD: "Z" stays, "Left Shift" is LS, "Button 4" is B4, "Space" is Spa. */
public final class KeyLabel {

    private static final int ROOM = 3;

    private KeyLabel() {
    }

    public static String brief(String name) {
        String key = name.strip();
        if (key.length() <= ROOM) {
            return key.length() == 1 ? key.toUpperCase(Locale.ROOT) : key;
        }
        String[] words = key.split("\\s+");
        if (words.length == 1) {
            return key.substring(0, ROOM);
        }
        StringBuilder brief = new StringBuilder();
        for (int i = 0; i < words.length && brief.length() < ROOM; i++) {
            brief.append(Character.isDigit(words[i].charAt(0)) ? words[i] : words[i].substring(0, 1).toUpperCase(Locale.ROOT));
        }
        return brief.toString();
    }
}
