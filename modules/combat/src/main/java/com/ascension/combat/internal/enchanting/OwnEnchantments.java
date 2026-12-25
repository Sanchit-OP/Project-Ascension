package com.ascension.combat.internal.enchanting;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.ultimate.Ultimates;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** What the enchantments with code of their own ask again and again: which level is on this item, and whom an area effect may touch. */
public final class OwnEnchantments {

    private OwnEnchantments() {
    }

    public static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, path));
    }

    /** The level on this item, 0 for none. {@code near} only says where to look the enchantment up. */
    public static int level(Entity near, ItemStack stack, ResourceKey<Enchantment> enchantment) {
        if (stack == null || stack.isEmpty() || !stack.isEnchanted()) {
            return 0;
        }
        return near.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(enchantment)
                .map(found -> EnchantmentHelper.getItemEnchantmentLevel(found, stack)).orElse(0);
    }

    /** A monster, alive: area effects leave animals, villagers, pets and other players alone. */
    public static boolean isMonster(Entity entity) {
        return entity instanceof Enemy && entity instanceof LivingEntity living && living.isAlive();
    }

    public static boolean isBoss(Entity entity) {
        return entity.getType().is(Ultimates.BOSSES);
    }

    /** Magic damage from this player to the one in the middle and to every monster within {@code radius} of it. */
    static void magicAround(ServerPlayer player, LivingEntity middle, double radius, float damage) {
        for (LivingEntity near : player.level().getEntitiesOfClass(LivingEntity.class, middle.getBoundingBox().inflate(radius),
                one -> one == middle || isMonster(one))) {
            if (near.isAlive()) {
                MagicDamage.applyStrike(near, player.damageSources().indirectMagic(player, player), damage);
            }
        }
    }
}
