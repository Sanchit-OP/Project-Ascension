package com.ascension.combat.internal.ultimate;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server settings for ultimates. Off until they have a look of their own: today they would hit without showing anything. */
public final class UltimateConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Ultimates").push("ultimates");
        ENABLED = builder.comment(
                "Whether fighting charges an ultimate and players can use it.",
                "Off for now: the rules work, but nothing is drawn yet.").define("enabled", false);
        builder.pop();
        SPEC = builder.build();
    }

    private UltimateConfig() {
    }
}
