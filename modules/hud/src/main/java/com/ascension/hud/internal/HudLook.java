package com.ascension.hud.internal;

import java.util.Locale;

/**
 * The two looks the HUD is drawn in (docs/technical/hud.md section 8): steel and worn brass, or lines of light on dark glass. A player
 * chooses in {@code ascension_hud-client.toml}; each has its own pictures and nothing else of its own.
 */
public enum HudLook {
    FORGED, CLEAN;

    /** What a player gets who has not chosen. */
    public static final HudLook DEFAULT = FORGED;

    private final String sheet = name().toLowerCase(Locale.ROOT);

    /** The first part of its pictures' names: {@code textures/gui/hud/<this>_<scale>.png}. */
    public String sheet() {
        return sheet;
    }
}
