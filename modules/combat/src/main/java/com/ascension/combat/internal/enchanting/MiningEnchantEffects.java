package com.ascension.combat.internal.enchanting;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Two enchantments for digging.
 *
 * <ul>
 *   <li><b>Forge Touch</b> (pickaxes): what an ore drops is smelted already, by whatever furnace recipe there is for it, so it works for every mod's ore
 *       and after Fortune has counted. The furnace's experience comes with it.</li>
 *   <li><b>Tunneler</b> (pickaxes and shovels): digs the eight blocks round the one that was dug as well, flat to the side that was looked at. Each is
 *       dug by the player in the ordinary way, so claims, tool wear, hunger and drops are what they always are. Sneaking digs one.</li>
 * </ul>
 */
public final class MiningEnchantEffects {

    static final ResourceKey<Enchantment> FORGE_TOUCH = OwnEnchantments.key("forge_touch");
    static final ResourceKey<Enchantment> TUNNELER = OwnEnchantments.key("tunneler");

    /** How much harder than the block that was dug its neighbours may be: enough for an ore in deepslate, not for obsidian. */
    private static final float HARDER = 3.0f;

    /** Set while the eight are dug, so that they do not dig eight more. On the server's thread only. */
    private static boolean tunnelling;

    private MiningEnchantEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOW, MiningEnchantEffects::onDrops);
        bus.addListener(EventPriority.LOWEST, MiningEnchantEffects::onBreak); // last: a claim that forbids the block has said so by then
    }

    private static void onDrops(BlockDropsEvent event) {
        if (!event.getState().is(Tags.Blocks.ORES) || event.getBreaker() == null || OwnEnchantments.level(event.getBreaker(), event.getTool(), FORGE_TOUCH) <= 0) {
            return;
        }
        float experience = 0.0f;
        for (ItemEntity drop : event.getDrops()) {
            ItemStack raw = drop.getItem();
            AbstractCookingRecipe recipe = smelting(event.getLevel(), raw);
            ItemStack smelted = recipe == null ? ItemStack.EMPTY : recipe.getResultItem(event.getLevel().registryAccess());
            if (!smelted.isEmpty()) {
                drop.setItem(smelted.copyWithCount(smelted.getCount() * raw.getCount()));
                experience += recipe.getExperience() * raw.getCount();
            }
        }
        int whole = Mth.floor(experience);
        if (event.getLevel().random.nextFloat() < experience - whole) {
            whole++;
        }
        event.setDroppedExperience(event.getDroppedExperience() + whole);
    }

    private static AbstractCookingRecipe smelting(ServerLevel level, ItemStack raw) {
        SingleRecipeInput input = new SingleRecipeInput(raw);
        Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        if (found.isEmpty()) {
            found = level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, input, level);
        }
        return found.map(RecipeHolder::value).orElse(null);
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (tunnelling || !(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown() || player.isCreative()
                || player instanceof FakePlayer) { // a machine that digs with a tool digs what it is aimed at
            return;
        }
        ItemStack tool = player.getMainHandItem();
        BlockPos dug = event.getPos();
        float hardness = event.getState().getDestroySpeed(player.level(), dug);
        if (OwnEnchantments.level(player, tool, TUNNELER) <= 0 || hardness <= 0.0f || !suits(tool, event.getState())) {
            return;
        }
        if (!(player.pick(player.blockInteractionRange() + 1.0, 1.0f, false) instanceof BlockHitResult look) || look.getType() != HitResult.Type.BLOCK) {
            return;
        }
        Direction.Axis through = look.getDirection().getAxis();
        tunnelling = true;
        try {
            for (BlockPos near : BlockPos.betweenClosed(dug.offset(-1, -1, -1), dug.offset(1, 1, 1))) {
                if (near.equals(dug) || near.get(through) != dug.get(through)) {
                    continue;
                }
                BlockState state = player.level().getBlockState(near);
                float hard = state.getDestroySpeed(player.level(), near);
                if (state.isAir() || hard < 0.0f || hard > hardness + HARDER || state.hasBlockEntity() || !suits(tool, state)) {
                    continue;
                }
                player.gameMode.destroyBlock(near.immutable());
                if (player.getMainHandItem() != tool || tool.isEmpty()) {
                    break; // it broke
                }
            }
        } finally {
            tunnelling = false;
        }
    }

    /** Dug faster with this tool than by hand, and giving its drops. */
    private static boolean suits(ItemStack tool, BlockState state) {
        return tool.getDestroySpeed(state) > 1.0f && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state));
    }
}
