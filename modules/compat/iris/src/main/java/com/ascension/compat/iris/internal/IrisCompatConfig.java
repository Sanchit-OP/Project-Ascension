package com.ascension.compat.iris.internal;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The one setting: how often the shadows are drawn. */
public final class IrisCompatConfig {

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue SHADOWS_A_SECOND;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SHADOWS_A_SECOND = builder
                .comment("With a shader pack on: how often a second the sun's shadows are drawn, at most.",
                        "Drawing them for every frame costs about a sixth of the processor's time and shows nothing more.",
                        "0 draws them for every frame, as Iris does by itself.")
                .defineInRange("shadowsPerSecond", 60, 0, 1000);
        SPEC = builder.build();
    }

    private IrisCompatConfig() {
    }

    /** Nanoseconds a shadow map is good for; 0 for no time at all. */
    static long goodFor() {
        int often = SPEC.isLoaded() ? SHADOWS_A_SECOND.getAsInt() : 0;
        return often == 0 ? 0L : 1_000_000_000L / often;
    }
}
