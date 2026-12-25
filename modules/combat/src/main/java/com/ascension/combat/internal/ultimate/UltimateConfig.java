package com.ascension.combat.internal.ultimate;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server settings for ultimates and finishers. The ultimates' switch was called {@code enabled} and was off while nothing was drawn; it has another name now, so
 * that a server whose file still says so gets them.
 */
public final class UltimateConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue FINISHERS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Ultimates").push("ultimates");
        ENABLED = builder.comment(
                "Whether fighting charges an ultimate and players can use it.",
                "It fills in 80 seconds of fighting hostile mobs, rests for 5 minutes after use, and opens with the fifth milestone.").define("allowed", true);
        builder.pop();
        builder.comment("Finishers").push("finishers");
        FINISHERS = builder.comment(
                "Whether a mob that the next swing would kill anyway can be finished: sneak and use the hand on it.",
                "It heals 10% of the player's health and fills 10% of the ultimate, at most once in 20 seconds. Never bosses, players, pets or villagers.").define("enabled", true);
        builder.pop();
        SPEC = builder.build();
    }

    private UltimateConfig() {
    }
}
