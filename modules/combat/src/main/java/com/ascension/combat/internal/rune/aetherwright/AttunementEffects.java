package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.api.stat.StatReader;
import com.ascension.combat.internal.mechanics.TimedModifiers;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.Runes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aetherwright's Attunement minor (docs/technical/rune-system.md section 4.3): a share of your Attack Damage also counts as Magic Power, so the path
 * works with any weapon from the first iron sword.
 *
 * <p>It is a modifier on Magic Power under "Runes", so everything that reads the stat has it, the character sheet too. Attack Damage changes with every
 * change of hands and every effect, so the player's own tick compares two numbers and touches the attribute only when they differ. Its number:
 * {@code power_per_attack_damage}, a fraction.
 */
public final class AttunementEffects {

    public static final ResourceLocation ID = Runes.id("attunement");
    private static final ResourceLocation MODIFIER_ID = Runes.id("rune/attunement");

    private AttunementEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(AttunementEffects::onPlayerTick);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        double wanted = Runes.active(player, ID)
                .map(rune -> rune.value("power_per_attack_damage", 0.4) * StatReader.value(player, CombatStats.ATTACK_DAMAGE)).orElse(0.0);
        double given = TimedModifiers.amount(player, CombatStats.MAGIC_POWER.attribute(), MODIFIER_ID);
        if (Math.abs(wanted - given) > 1.0e-4) {
            RuneModifiers.set(player, CombatStats.MAGIC_POWER.attribute(), MODIFIER_ID, wanted, AttributeModifier.Operation.ADD_VALUE);
        }
    }
}
