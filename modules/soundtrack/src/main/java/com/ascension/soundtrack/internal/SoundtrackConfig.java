package com.ascension.soundtrack.internal;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client configuration ({@code ascension_soundtrack-client.toml}, ADR-0034).
 *
 * <p>{@code enabled} off means this mod chooses nothing and vanilla's music plays everywhere. Our tracks and
 * vanilla's take turns (Sanchit, 2026-12-14), so there is no per-world switch: how often ours plays is the
 * {@code share} in {@code music_rules.json}.
 */
public final class SoundtrackConfig {

    public static final ModConfigSpec SPEC;
    public static final SoundtrackConfig INSTANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new SoundtrackConfig(builder);
        SPEC = builder.build();
    }

    public final ModConfigSpec.BooleanValue enabled;

    private SoundtrackConfig(ModConfigSpec.Builder builder) {
        builder.comment("Ascension Soundtrack").push("soundtrack");

        enabled = builder
                .comment("Play Ascension's music. Off: vanilla's music everywhere, as if this mod were not installed.")
                .define("enabled", true);

        builder.pop();
    }
}
