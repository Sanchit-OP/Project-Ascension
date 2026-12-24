package com.ascension.hud.client;

import java.util.Locale;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Which look the HUD has. The old one until Sanchit has chosen between the two new ones, which a dev client shows with
 * {@code /hudlab forged} or {@code clean} (docs/technical/hud.md). Goes away with the looks that are not chosen.
 */
@OnlyIn(Dist.CLIENT)
public enum HudLook {
    OLD, FORGED, CLEAN;

    final String sheet = name().toLowerCase(Locale.ROOT);

    private static HudLook current = OLD;

    static HudLook current() {
        return current;
    }

    public static void choose(String name) {
        current = valueOf(name.toUpperCase(Locale.ROOT));
    }
}
