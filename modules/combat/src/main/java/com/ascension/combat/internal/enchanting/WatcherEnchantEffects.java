package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a helmet sees and what boots land on.
 *
 * <ul>
 *   <li><b>Hunter's Sight</b> (helmets): whoever sneaks without moving for a second sees the monsters round them glow through the walls. It is the
 *       game's own glow, so friends see it too: one scouts for all.</li>
 *   <li><b>Meteor Boots</b> (boots): a long fall does not hurt, and its landing throws and hurts every monster round it, the more the further the fall.</li>
 * </ul>
 *
 * <p>The sight asks once in half a second, and only of a player who sneaks and stands still; nothing is searched for anybody else (ADR-0007).
 */
public final class WatcherEnchantEffects {

    static final ResourceKey<Enchantment> HUNTERS_SIGHT = OwnEnchantments.key("hunters_sight");
    static final ResourceKey<Enchantment> METEOR_BOOTS = OwnEnchantments.key("meteor_boots");

    /** Placeholders to tune by playing. */
    private static final int LOOKS_EVERY = 10;
    private static final double SIGHT_PER_LEVEL = 16.0;
    private static final int GLOWS_FOR = 25;
    static final float LEAST_FALL = 4.0f;
    private static final float MOST_FALL = 40.0f;
    private static final float IMPACT_PER_LEVEL = 3.0f;
    private static final float IMPACT_PER_BLOCK = 0.35f;
    private static final float IMPACT_PER_AD = 0.3f;

    private WatcherEnchantEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(WatcherEnchantEffects::onPlayerTick);
        bus.addListener(WatcherEnchantEffects::onFall);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown() || (player.tickCount + player.getId()) % LOOKS_EVERY != 0) {
            return;
        }
        int level = OwnEnchantments.level(player, player.getItemBySlot(EquipmentSlot.HEAD), HUNTERS_SIGHT);
        if (level <= 0) {
            return;
        }
        Vec3 stoodAt = player.getData(EnchantingAttachments.WATCHES_FROM.get());
        player.setData(EnchantingAttachments.WATCHES_FROM.get(), player.position());
        if (stoodAt.distanceToSqr(player.position()) > 1.0E-3) {
            return;
        }
        for (LivingEntity near : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SIGHT_PER_LEVEL * level),
                OwnEnchantments::isMonster)) {
            near.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWS_FOR, 0, false, false), player);
        }
    }

    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getDistance() < LEAST_FALL) {
            return;
        }
        int level = OwnEnchantments.level(player, player.getItemBySlot(EquipmentSlot.FEET), METEOR_BOOTS);
        if (level <= 0) {
            return;
        }
        float fall = Math.min(MOST_FALL, event.getDistance());
        event.setDamageMultiplier(0.0f);
        ServerLevel world = player.serverLevel();
        double radius = 3.0 + fall / 10.0;
        float damage = IMPACT_PER_LEVEL * level + IMPACT_PER_BLOCK * level * fall + IMPACT_PER_AD * AbilityScaling.attackDamage(player);
        for (LivingEntity near : world.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius, 2.0, radius), OwnEnchantments::isMonster)) {
            near.hurt(world.damageSources().mobAttack(player), damage);
            near.knockback(0.8 + fall * 0.03, player.getX() - near.getX(), player.getZ() - near.getZ());
        }
        BlockState ground = world.getBlockState(player.getOnPos());
        if (!ground.isAir()) {
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), player.getX(), player.getY() + 0.1, player.getZ(),
                    40 + (int) (fall * 3), radius * 0.4, 0.1, radius * 0.4, 0.2);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                0.4f + fall * 0.01f, 1.2f);
    }
}
