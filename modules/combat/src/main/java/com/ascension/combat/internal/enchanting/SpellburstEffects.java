package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.joml.Vector3f;

/**
 * Spellburst (melee weapons, bows and crossbows): every third hit bursts into magic round what was hit.
 *
 * <p>Made for whoever wants to fight with magic on Earth (Sanchit, 2026-12-26: "no one was going for the magic route"): little without Magic Power, a lot
 * with it. With {@code spellwoven} on the armour it is what a magic player has before the first legendary.
 */
public final class SpellburstEffects {

    static final ResourceKey<Enchantment> SPELLBURST = OwnEnchantments.key("spellburst");

    /** Placeholders to tune by playing. */
    static final int HITS = 3;
    static final float PER_LEVEL = 3.0f;
    static final float PER_LEVEL_PER_MP = 0.2f;
    static final double RADIUS = 3.0;
    private static final long FORGOTTEN_AFTER = 120L;
    /** However fast the weapon: one burst in half a second. */
    private static final long GAP = 10L;

    private static final DustColorTransitionOptions MOTE =
            new DustColorTransitionOptions(new Vector3f(0.92f, 0.80f, 1.0f), new Vector3f(0.42f, 0.16f, 0.95f), 1.3f);

    /** The hits of one player. Never saved. */
    public static final class Charge {
        int hits;
        long lastHit;
        long burstAt;
    }

    private SpellburstEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(SpellburstEffects::onDealt);
    }

    private static void onDealt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer player) || event.getEntity() == player) {
            return;
        }
        ItemStack weapon;
        if (event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            weapon = player.getMainHandItem();
        } else if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow && arrow.getWeaponItem() != null) {
            weapon = arrow.getWeaponItem();
        } else {
            return;
        }
        int level = OwnEnchantments.level(player, weapon, SPELLBURST);
        if (level <= 0) {
            return;
        }
        Charge charge = player.getData(EnchantingAttachments.SPELLBURST.get());
        long now = player.level().getGameTime();
        charge.hits = now - charge.lastHit > FORGOTTEN_AFTER ? 1 : charge.hits + 1;
        charge.lastHit = now;
        if (charge.hits >= HITS && now - charge.burstAt >= GAP) {
            charge.hits = 0;
            charge.burstAt = now;
            burst(player, event.getEntity(), level * (PER_LEVEL + PER_LEVEL_PER_MP * AbilityScaling.magicPower(player)));
        }
    }

    private static void burst(ServerPlayer player, LivingEntity middle, float damage) {
        ServerLevel world = player.serverLevel();
        double y = middle.getY(0.45);
        for (int i = 0; i < 28; i++) { // a ring that is thrown outward from the one that was hit
            float angle = i * Mth.TWO_PI / 28;
            double x = Mth.cos(angle);
            double z = Mth.sin(angle);
            world.sendParticles(MOTE, middle.getX() + x * RADIUS * 0.8, y, middle.getZ() + z * RADIUS * 0.8, 1, 0.05, 0.05, 0.05, 0.0);
            world.sendParticles(ParticleTypes.WITCH, middle.getX() + x * 0.7, y, middle.getZ() + z * 0.7, 0, x, 0.1, z, 0.6);
        }
        world.sendParticles(ParticleTypes.ENCHANTED_HIT, middle.getX(), y, middle.getZ(), 16, 0.3, 0.4, 0.3, 0.5);
        world.playSound(null, middle.getX(), middle.getY(), middle.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9f, 0.6f);
        OwnEnchantments.magicAround(player, middle, RADIUS, damage);
    }
}
