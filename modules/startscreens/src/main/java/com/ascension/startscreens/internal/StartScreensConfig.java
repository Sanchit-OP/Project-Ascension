package com.ascension.startscreens.internal;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client configuration ({@code ascension_startscreens-client.toml}).
 *
 * <p>{@code ourScreens} stays at the top of the file, outside any section: {@code ascension_firstwindow} reads this one
 * line itself, long before NeoForge can read a config file.
 */
public final class StartScreensConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue OUR_SCREENS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        OUR_SCREENS = builder
                .comment("Project Ascension's own loading, title, world list and pause screens.",
                        "Off: Minecraft's and NeoForge's own, as if this mod were not installed.",
                        "The first loading window follows at the next start.")
                .define("ourScreens", true);
        SPEC = builder.build();
    }

    private StartScreensConfig() {
    }

    public static boolean ourScreens() {
        return !SPEC.isLoaded() || OUR_SCREENS.get();
    }

    public static void setOurScreens(boolean on) {
        OUR_SCREENS.set(on);
        SPEC.save();
    }
}
