package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.TeamFire;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Shared Burden (chestplates): a share of what a teammate nearby is about to lose is taken by the wearer instead, and the wearer's own Armor and Magic
 * Resist cut it once more, so a tank beside a friend makes the blow smaller for both. The wearer can die of it.
 *
 * <p>Only for real teammates ({@link TeamFire#areFriends}). What one takes over is never passed on to a third, falls and hunger are everybody's own, and
 * the void takes no substitutes.
 */
public final class SharedBurdenEffects {

    static final ResourceKey<Enchantment> SHARED_BURDEN = OwnEnchantments.key("shared_burden");

    /** Placeholders to tune by playing. */
    static final float SHARE_PER_LEVEL = 0.15f;
    private static final double REACH = 12.0;

    /** Set while somebody takes over a share, on the server's thread only. */
    private static boolean handingOver;

    private SharedBurdenEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, SharedBurdenEffects::onDamage);
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        if (handingOver || event.getNewDamage() <= 0.0f || !(event.getEntity() instanceof ServerPlayer hurt)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getSource().is(DamageTypeTags.IS_FALL)
                || event.getSource().is(DamageTypes.STARVE)) {
            return;
        }
        ServerPlayer bearer = null;
        int level = 0;
        for (ServerPlayer other : hurt.serverLevel().players()) {
            if (other != hurt && other.isAlive() && !other.isSpectator() && !other.isCreative() && other.distanceToSqr(hurt) <= REACH * REACH) {
                int worn = OwnEnchantments.level(other, other.getItemBySlot(EquipmentSlot.CHEST), SHARED_BURDEN);
                if (worn > level && TeamFire.areFriends(hurt, other)) {
                    level = worn;
                    bearer = other;
                }
            }
        }
        if (bearer == null) {
            return;
        }
        float share = event.getNewDamage() * SHARE_PER_LEVEL * level;
        event.setNewDamage(event.getNewDamage() - share);
        int frames = bearer.invulnerableTime;
        handingOver = true;
        try {
            bearer.invulnerableTime = 0; // a blow of their own a moment ago does not make their friend's free
            bearer.hurt(event.getSource(), share);
        } finally {
            handingOver = false;
            bearer.invulnerableTime = frames;
        }
        hurt.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, bearer.getX(), bearer.getY(0.7), bearer.getZ(), 6, 0.3, 0.3, 0.3, 0.1);
    }
}
