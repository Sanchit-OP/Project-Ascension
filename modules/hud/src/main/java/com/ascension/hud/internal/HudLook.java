package com.ascension.hud.internal;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/**
 * The two looks the HUD is drawn in (docs/technical/hud.md section 8): steel and worn brass, or lines of light on dark glass. A player
 * chooses on the mod's settings page or in {@code ascension_hud-client.toml}; each has its own pictures and nothing else of its own.
 */
public enum HudLook implements TranslatableEnum {
    FORGED, CLEAN;

    /** What a player gets who has not chosen. Whoever has started the game once has it in the file, so change this before a release. */
    public static final HudLook DEFAULT = FORGED;

    private final String sheet = name().toLowerCase(Locale.ROOT);

    /** The first part of its pictures' names: {@code textures/gui/hud/<this>_<scale>.png}. */
    public String sheet() {
        return sheet;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("ascension_hud.look." + sheet);
    }
}
