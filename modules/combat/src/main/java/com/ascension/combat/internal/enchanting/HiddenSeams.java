package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.Stasis;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Hidden Seams (leggings): more room to carry things, nine slots a level, opened like a small chest by a key or by a right click on the worn leggings.
 *
 * <p><b>What is in them belongs to the player, not to the leggings.</b> It is saved with the player. So nothing is lost when the leggings break, are
 * taken off, sold or ground clean: the slots are only out of reach until leggings with enough of them are worn again. A second pair opens the same
 * ones. On death all of it falls with the rest, except what is Soulbound, and nothing falls when the world keeps inventories.
 */
public final class HiddenSeams {

    static final ResourceKey<Enchantment> HIDDEN_SEAMS = OwnEnchantments.key("hidden_seams");

    public static final int ROW = 9;
    public static final int MOST_ROWS = 3;

    private HiddenSeams() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, HiddenSeams::onDrops); // early: whatever gathers a dead player's things up gets these too
    }

    /** How many rows the leggings this player wears open, 0 for none. Asked by the client as well, for the click on the leggings. */
    public static int rows(Player player) {
        return Math.min(MOST_ROWS, OwnEnchantments.level(player, player.getItemBySlot(EquipmentSlot.LEGS), HIDDEN_SEAMS));
    }

    /** Asked for by the player's client; everything is decided here. */
    public static void open(ServerPlayer player) {
        int rows = rows(player);
        if (rows <= 0 || !player.isAlive() || player.isSpectator() || Stasis.holds(player)) {
            return;
        }
        ItemStackHandler kept = player.getData(EnchantingAttachments.SEAMS.get());
        MenuType<ChestMenu> look = rows == 1 ? MenuType.GENERIC_9x1 : rows == 2 ? MenuType.GENERIC_9x2 : MenuType.GENERIC_9x3;
        player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new ChestMenu(look, id, inventory, new Opened(player, kept, rows), rows),
                Component.translatable("enchantment.ascension_combat.hidden_seams")));
    }

    /** The rows in reach, as the menu wants them. Every change goes straight to what is saved, so there is nothing to lose when the screen is torn away. */
    private static final class Opened extends SimpleContainer {

        private final ServerPlayer owner;
        private final ItemStackHandler kept;
        private final int rows;
        private final boolean filled;

        Opened(ServerPlayer owner, ItemStackHandler kept, int rows) {
            super(rows * ROW);
            this.owner = owner;
            this.kept = kept;
            this.rows = rows;
            for (int slot = 0; slot < getContainerSize(); slot++) {
                setItem(slot, kept.getStackInSlot(slot));
            }
            this.filled = true;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (filled) {
                for (int slot = 0; slot < getContainerSize(); slot++) {
                    kept.setStackInSlot(slot, getItem(slot));
                }
            }
        }

        /** It closes by itself when the leggings come off. */
        @Override
        public boolean stillValid(Player player) {
            return player == owner && player.isAlive() && rows(player) >= rows;
        }
    }

    private static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(EnchantingAttachments.SEAMS.get())
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        Holder<Enchantment> soulbound = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Soulbound.ENCHANTMENT).orElse(null);
        ItemStackHandler kept = player.getData(EnchantingAttachments.SEAMS.get());
        for (int slot = 0; slot < kept.getSlots(); slot++) {
            ItemStack stack = kept.getStackInSlot(slot);
            if (stack.isEmpty() || soulbound != null && EnchantmentHelper.getItemEnchantmentLevel(soulbound, stack) > 0) {
                continue;
            }
            kept.setStackInSlot(slot, ItemStack.EMPTY);
            ItemEntity dropped = new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), stack);
            dropped.setPickUpDelay(40);
            event.getDrops().add(dropped);
        }
    }
}
