package com.ascension.combat.internal.enchanting;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.ultimate.Ultimates;
import com.mojang.datafixers.util.Pair;
import java.util.Iterator;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Knowledge of the Ages (docs/progression/enchantments.md): what a monster would have dropped becomes experience instead. How much each item is
 * worth is data, in the enchantment's own effect {@code ascension_combat:experience_per_drop}; vanilla's {@code mob_experience} cannot count drops.
 *
 * <p><b>Only ordinary things are taken</b>: plain items that stack, of common rarity. Gear, anything enchanted, named or filled, and anything rarer
 * falls as always, so a sword that a zombie picked up is never lost to it. Bosses are left alone, because their hearts and keys are the way on, and
 * so is everything that is not a monster: animals still give meat, and a chested donkey what it carried.
 */
public final class KnowledgeOfTheAges {

    private static final DeferredRegister<DataComponentType<?>> EFFECTS =
            DeferredRegister.create(Registries.ENCHANTMENT_EFFECT_COMPONENT_TYPE, AscensionCombat.MOD_ID);

    private static final Supplier<DataComponentType<LevelBasedValue>> EXPERIENCE_PER_DROP = EFFECTS.register("experience_per_drop",
            () -> DataComponentType.<LevelBasedValue>builder().persistent(LevelBasedValue.CODEC).build());

    private KnowledgeOfTheAges() {
    }

    static void register(IEventBus modBus, IEventBus gameBus) {
        EFFECTS.register(modBus);
        gameBus.addListener(EventPriority.LOW, KnowledgeOfTheAges::onDrops); // late: what others add to the drops counts too
    }

    private static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer) || !(dead.level() instanceof ServerLevel level)
                || !(dead instanceof Enemy) || dead.getType().is(Ultimates.BOSSES)) {
            return;
        }
        ItemStack weapon = event.getSource().getWeaponItem();
        if (weapon == null || weapon.isEmpty()) {
            return;
        }
        Pair<LevelBasedValue, Integer> knowledge = EnchantmentHelper.getHighestLevel(weapon, EXPERIENCE_PER_DROP.get());
        if (knowledge == null) {
            return;
        }

        int items = 0;
        for (Iterator<ItemEntity> drops = event.getDrops().iterator(); drops.hasNext(); ) {
            ItemStack stack = drops.next().getItem();
            if (isOrdinary(stack)) {
                items += stack.getCount();
                drops.remove();
            }
        }
        if (items > 0) {
            ExperienceOrb.award(level, dead.position(), Math.round(items * knowledge.getFirst().calculate(knowledge.getSecond())));
        }
    }

    private static boolean isOrdinary(ItemStack stack) {
        return stack.isStackable() && stack.getRarity() == Rarity.COMMON && stack.getComponentsPatch().isEmpty();
    }
}
