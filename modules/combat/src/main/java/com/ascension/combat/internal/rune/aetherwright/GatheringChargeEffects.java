package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.rune.GrowingStat;
import com.ascension.combat.internal.rune.Runes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Aetherwright's Gathering Charge minor, a <b>growing rune</b> (docs/technical/rune-system.md sections 4.3 and 4.5): Magic Power that grows with every
 * new kind of enemy you defeat, up to a cap. The counting is {@link com.ascension.combat.internal.rune.RuneGrowth}. Its number is
 * {@code power_per_kind}, and {@code growth_cap} on the rune itself.
 */
public final class GatheringChargeEffects {

    public static final ResourceLocation ID = Runes.id("gathering_charge");
    private static final ResourceLocation MODIFIER_ID = Runes.id("rune/gathering_charge");

    private GatheringChargeEffects() {
    }

    public static void refresh(ServerPlayer player) {
        GrowingStat.refresh(player, ID, "power_per_kind", 0.6, CombatStats.MAGIC_POWER, MODIFIER_ID);
    }
}
