package com.ascension.combat.internal.mobs;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Two dials for how hard mobs hit (docs/progression/balance.md section 2), read at each hit, so turning one works at once and needs no restart. */
public final class MobConfig {

    public static final ModConfigSpec SPEC;
    public static final MobConfig INSTANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new MobConfig(builder);
        SPEC = builder.build();
    }

    public final ModConfigSpec.DoubleValue bossDamage;
    public final ModConfigSpec.DoubleValue mobDamage;

    private MobConfig(ModConfigSpec.Builder builder) {
        builder.comment("How hard mobs hit, on top of the numbers in data/*/mob_difficulty. Saved changes count from the next hit on.").push("mobs");
        bossDamage = builder.comment("Every hit of a boss, times this. 1.0 is as designed, 0.5 half, 2.0 double.").defineInRange("bossDamage", 1.0, 0.0, 10.0);
        mobDamage = builder.comment("Every hit of any other mob, times this. Tamed animals are left alone.").defineInRange("mobDamage", 1.0, 0.0, 10.0);
        builder.pop();
    }
}
