package com.ascension.hud.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Whole numbers as words, made once each, so that a number on the screen costs nothing a frame (ADR-0007). */
@OnlyIn(Dist.CLIENT)
final class HudNumbers {

    private static final int KEPT = 1024;
    private static final String[] PLAIN = new String[KEPT];
    private static final String[] MORE = new String[KEPT];

    private HudNumbers() {
    }

    static String of(int number) {
        if (number < 0 || number >= KEPT) {
            return Integer.toString(number);
        }
        return PLAIN[number] == null ? PLAIN[number] = Integer.toString(number) : PLAIN[number];
    }

    /** With a plus before it. */
    static String more(int number) {
        if (number < 0 || number >= KEPT) {
            return "+" + number;
        }
        return MORE[number] == null ? MORE[number] = "+" + number : MORE[number];
    }
}
