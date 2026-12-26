package com.ascension.combat.internal.enchanting.library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

/**
 * The library's screen logic. The enchantments are numbered by the registry sorted by id, which is the same on both sides, so the
 * library's contents and the current selection travel as two small lists of {@link DataSlot}s, and the screen's clicks travel as
 * vanilla's menu-button presses (button {@code i} toggles enchantment {@code i}; button {@code catalog size} takes the combination).
 * No packet of our own. The library also keeps experience, as points and for everybody who uses it: two more kinds of button put a number of levels in or
 * take them out, and carry that number in their own.
 *
 * <p>Slots: 0 takes enchanted books and absorbs them into the library at once (copies add up to higher levels, what goes past the highest becomes
 * experience, and a book that raised nothing comes back blank); 1 holds the blank book the combination is written
 * on; 2 is where the finished book appears. A combination costs experience levels (the sum of its levels), may hold at most
 * {@link #SELECT_MAX} enchantments, and must be compatible with itself.
 */
public final class LibraryMenu extends AbstractContainerMenu {

    public static final int INPUT = 0;
    public static final int BLANK = 1;
    public static final int OUTPUT = 2;

    /** Most enchantments one combination may hold, so a book never exceeds what an item may carry. */
    public static final int SELECT_MAX = 6;

    /** Most levels one press moves; more than {@link StoredExperience#MOST} points hold. */
    public static final int MOST_LEVELS = 20_000;
    private static final int STORE = 100_000;
    private static final int TAKE = 200_000;

    private final Player player;
    private final ContainerLevelAccess access;
    @Nullable
    private final EnchantmentLibraryBlockEntity library;
    private final Container container = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            LibraryMenu.this.slotsChanged(this);
        }
    };
    private final List<Holder<Enchantment>> catalog;
    private final DataSlot[] stored;
    private final DataSlot[] selected;
    /** How far each stored enchantment is on the way to its next level, in thousandths. */
    private final DataSlot[] share;
    /** Blank books to hand back. Not at once: a shift-click is still busy with the slot the book came from. */
    private int blanks;
    /** The stored experience points: a data slot carries 16 bits, so they come in two halves of 15. */
    private final DataSlot experienceLow = DataSlot.standalone();
    private final DataSlot experienceHigh = DataSlot.standalone();

    /** Client side: contents arrive through the data slots. */
    public LibraryMenu(int id, Inventory inventory) {
        this(id, inventory, null, ContainerLevelAccess.NULL);
    }

    public LibraryMenu(int id, Inventory inventory, @Nullable EnchantmentLibraryBlockEntity library, ContainerLevelAccess access) {
        super(LibraryContent.MENU.get(), id);
        this.player = inventory.player;
        this.library = library;
        this.access = access;

        List<Holder<Enchantment>> all = new ArrayList<>();
        player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(all::add);
        all.sort(Comparator.comparing(holder -> holder.getKey().location().toString()));
        this.catalog = List.copyOf(all);
        this.stored = new DataSlot[catalog.size()];
        this.selected = new DataSlot[catalog.size()];
        this.share = new DataSlot[catalog.size()];
        for (int i = 0; i < catalog.size(); i++) {
            stored[i] = addDataSlot(DataSlot.standalone());
            selected[i] = addDataSlot(DataSlot.standalone());
            share[i] = addDataSlot(DataSlot.standalone());
        }
        addDataSlot(experienceLow);
        addDataSlot(experienceHigh);

        addSlot(new Slot(container, INPUT, 145, 30) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.ENCHANTED_BOOK);
            }
        });
        addSlot(new Slot(container, BLANK, 145, 107) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.BOOK);
            }
        });
        addSlot(new Slot(container, OUTPUT, 220, 107) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 142 + col * 18, 144 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 142 + col * 18, 204));
        }
    }

    public List<Holder<Enchantment>> catalog() {
        return catalog;
    }

    public int storedLevel(int index) {
        return stored[index].get();
    }

    /** How far it is on the way to its next level, in thousandths. */
    public int share(int index) {
        return share[index].get();
    }

    public boolean isSelected(int index) {
        return selected[index].get() != 0;
    }

    /** Whether picking this one would be accepted: it goes with everything picked already, and there is room for it. */
    public boolean canPick(int index) {
        int count = 0;
        for (int i = 0; i < catalog.size(); i++) {
            if (isSelected(i)) {
                count++;
                if (i != index && !Enchantment.areCompatible(catalog.get(i), catalog.get(index))) {
                    return false;
                }
            }
        }
        return isSelected(index) || count < SELECT_MAX;
    }

    /** The button that puts this many of the player's levels in; 0 is all of their experience. */
    public static int storeButton(int levels) {
        return STORE + Math.min(levels, MOST_LEVELS);
    }

    /** The button that takes this many levels out; 0 is everything the library keeps. */
    public static int takeButton(int levels) {
        return TAKE + Math.min(levels, MOST_LEVELS);
    }

    public int storedExperience() {
        return experienceHigh.get() << 15 | experienceLow.get();
    }

    /** Levels the current selection would cost. */
    public int selectedCost() {
        List<Integer> levels = new ArrayList<>();
        for (int i = 0; i < catalog.size(); i++) {
            if (isSelected(i)) {
                levels.add(storedLevel(i));
            }
        }
        return levels.isEmpty() ? 0 : LibraryStore.cost(levels);
    }

    @Override
    public void slotsChanged(Container changed) {
        super.slotsChanged(changed);
        if (library == null || player.level().isClientSide) {
            return;
        }
        ItemStack book = container.getItem(INPUT);
        if (book.isEmpty()) {
            return;
        }
        ItemEnchantments enchantments = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return;
        }
        LibraryStore store = library.store();
        boolean copy = book.has(LibraryContent.COPY.get());
        boolean raised = false;
        long points = 0;
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            String id = holder.getKey().location().toString();
            if (copy) {
                raised |= store.learn(id, entry.getIntValue());
                continue;
            }
            LibraryStore.Joined joined = store.absorb(id, entry.getIntValue(), holder.value().getMaxLevel());
            raised |= joined.left() < LibraryStore.worth(entry.getIntValue());
            if (!holder.is(EnchantmentTags.CURSE)) {
                for (int spare : LibraryStore.books(joined.left())) {
                    points += StoredExperience.ofBook(holder.value().getMinCost(spare));
                }
            }
        }
        if (points > 0) {
            library.setExperience((int) Math.min(StoredExperience.MOST, library.experience() + points));
        }
        library.setChanged();
        if (!raised) {
            blanks++;
        }
        container.setItem(INPUT, ItemStack.EMPTY);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (points > 0) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5f, 0.8f);
        }
    }

    private void handBack() {
        while (blanks > 0) {
            blanks--;
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.BOOK));
        }
    }

    @Override
    public void broadcastChanges() {
        if (library != null) {
            handBack();
            experienceLow.set(library.experience() & 0x7FFF);
            experienceHigh.set(library.experience() >> 15);
            for (int i = 0; i < catalog.size(); i++) {
                String id = catalog.get(i).getKey().location().toString();
                stored[i].set(library.store().level(id));
                share[i].set(library.store().share(id));
                if (stored[i].get() == 0) {
                    selected[i].set(0);
                }
            }
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (library == null) {
            return false;
        }
        if (id >= 0 && id < catalog.size()) {
            return toggle(id);
        }
        if (id == catalog.size()) {
            return take(clicker);
        }
        if (id >= STORE && id <= STORE + MOST_LEVELS) {
            return moveExperience(clicker, true, id - STORE);
        }
        if (id >= TAKE && id <= TAKE + MOST_LEVELS) {
            return moveExperience(clicker, false, id - TAKE);
        }
        return false;
    }

    /**
     * This many levels (0: everything) from the player into the library, or the other way. Points are what moves: a level is worth more to somebody high up,
     * so ten levels put in at 40 are far more than ten for somebody at 5. The levels are set, not given: given, they would pass the Scholar rune and every
     * other mod that adds a share, and grow each time round.
     */
    private boolean moveExperience(Player clicker, boolean in, int levels) {
        long has = StoredExperience.pointsOf(clicker.experienceLevel, clicker.experienceProgress);
        long kept = library.experience();
        long moved = in ? Math.min(StoredExperience.MOST - kept, StoredExperience.putIn(clicker.experienceLevel, clicker.experienceProgress, levels))
                : StoredExperience.takeOut(clicker.experienceLevel, clicker.experienceProgress, levels, kept);
        if (moved <= 0 || !(clicker instanceof ServerPlayer player)) {
            return false;
        }
        long left = in ? has - moved : has + moved;
        library.setExperience((int) (in ? kept + moved : kept - moved));
        int level = StoredExperience.levelOf(left);
        player.setExperienceLevels(level);
        player.setExperiencePoints((int) (left - StoredExperience.pointsAt(level)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, in ? 0.7f : 1.1f);
        return true;
    }

    private boolean toggle(int index) {
        if (selected[index].get() != 0) {
            selected[index].set(0);
            return true;
        }
        if (stored[index].get() == 0) {
            return false;
        }
        int count = 0;
        for (int i = 0; i < catalog.size(); i++) {
            if (selected[i].get() != 0) {
                count++;
                if (!Enchantment.areCompatible(catalog.get(i), catalog.get(index))) {
                    return false;
                }
            }
        }
        if (count >= SELECT_MAX) {
            return false;
        }
        selected[index].set(1);
        return true;
    }

    private boolean take(Player clicker) {
        if (!container.getItem(OUTPUT).isEmpty() || !container.getItem(BLANK).is(Items.BOOK)) {
            return false;
        }
        List<Integer> levels = new ArrayList<>();
        ItemStack result = new ItemStack(Items.ENCHANTED_BOOK);
        for (int i = 0; i < catalog.size(); i++) {
            if (selected[i].get() != 0 && stored[i].get() > 0) {
                result.enchant(catalog.get(i), stored[i].get());
                levels.add(stored[i].get());
            }
        }
        if (levels.isEmpty()) {
            return false;
        }
        int cost = LibraryStore.cost(levels);
        if (!clicker.getAbilities().instabuild && clicker.experienceLevel < cost) {
            clicker.displayClientMessage(Component.translatable("container.ascension_combat.enchantment_library.too_costly", cost), true);
            return false;
        }
        if (!clicker.getAbilities().instabuild) {
            clicker.giveExperienceLevels(-cost);
        }
        container.removeItem(BLANK, 1);
        result.set(LibraryContent.COPY.get(), Unit.INSTANCE);
        container.setItem(OUTPUT, result);
        for (DataSlot slot : selected) {
            slot.set(0);
        }
        clicker.level().playSound(null, clicker.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.0f);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player mover, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 3) {
            if (!moveItemStackTo(stack, 3, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(Items.ENCHANTED_BOOK)) {
            if (!moveItemStackTo(stack, INPUT, INPUT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(Items.BOOK)) {
            if (!moveItemStackTo(stack, BLANK, BLANK + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player who) {
        return library == null || stillValid(access, who, LibraryContent.BLOCK.get());
    }

    @Override
    public void removed(Player who) {
        super.removed(who);
        handBack();
        access.execute((level, pos) -> clearContainer(who, container));
    }
}
