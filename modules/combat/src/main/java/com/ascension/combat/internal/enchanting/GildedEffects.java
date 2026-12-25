package com.ascension.combat.internal.enchanting;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/**
 * Gilded (armour): one worn piece with it counts as gold. Piglins leave its wearer alone as long as they have no other reason to be angry (a blow, an opened
 * chest); brutes never cared for gold and do not now.
 *
 * <p>That it keeps the Nether's rot off is not here: the planet's own ward names the enchantment by a tag
 * ({@code #ascension_worlds:wards_off_the_rot}), so neither module knows of the other.
 */
public final class GildedEffects {

    static final ResourceKey<Enchantment> GILDED = OwnEnchantments.key("gilded");

    private GildedEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(GildedEffects::onTarget);
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Piglin piglin && event.getNewAboutToBeSetTarget() instanceof Player player && !isAngryAt(piglin, player)
                && wearsIt(player)) {
            event.setCanceled(true);
        }
    }

    private static boolean isAngryAt(Piglin piglin, Player player) {
        Optional<UUID> foe = piglin.getBrain().getMemory(MemoryModuleType.ANGRY_AT);
        return foe.isPresent() && foe.get().equals(player.getUUID()) || piglin.getBrain().hasMemoryValue(MemoryModuleType.UNIVERSAL_ANGER);
    }

    static boolean wearsIt(LivingEntity wearer) {
        for (ItemStack worn : wearer.getArmorSlots()) {
            if (OwnEnchantments.level(wearer, worn, GILDED) > 0) {
                return true;
            }
        }
        return false;
    }
}
