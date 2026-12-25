package com.ascension.combat.internal.enchanting;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Blood Price (melee weapons): blows do much more damage, and a swing that lands costs a share of the wielder's own health. It takes them to one point of
 * health at the lowest and never kills. A swing that hits five monsters is paid for once.
 */
public final class BloodPriceEffects {

    static final ResourceKey<Enchantment> BLOOD_PRICE = OwnEnchantments.key("blood_price");

    /** Placeholders to tune by playing. */
    static final float MORE_PER_LEVEL = 0.15f;
    static final float COST_PER_LEVEL = 0.015f;
    private static final float LEAST_LEFT = 1.0f;

    private BloodPriceEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(BloodPriceEffects::onIncoming);
        bus.addListener(BloodPriceEffects::onDealt);
    }

    private static int level(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer player
                ? OwnEnchantments.level(player, player.getMainHandItem(), BLOOD_PRICE) : 0;
    }

    private static void onIncoming(LivingIncomingDamageEvent event) {
        int level = level(event.getSource());
        if (level > 0) {
            event.setAmount(event.getAmount() * (1.0f + MORE_PER_LEVEL * level));
        }
    }

    private static void onDealt(LivingDamageEvent.Post event) {
        int level = event.getNewDamage() > 0.0f ? level(event.getSource()) : 0;
        if (level <= 0 || !(event.getSource().getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        long now = player.level().getGameTime();
        if (player.getData(EnchantingAttachments.BLOOD_PAID_AT.get()) == now) {
            return;
        }
        player.setData(EnchantingAttachments.BLOOD_PAID_AT.get(), now);
        if (player.getHealth() > LEAST_LEFT) {
            player.setHealth(Math.max(LEAST_LEFT, player.getHealth() - player.getMaxHealth() * COST_PER_LEVEL * level));
            // At the knees: any higher and the heart fills the player's own view (seen in a film, 2026-12-26).
            player.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY(0.2), player.getZ(), 1, 0.3, 0.05, 0.3, 0.02);
        }
    }
}
