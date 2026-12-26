package com.ascension.combat.internal.enchanting.library;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The library's contents: each stored enchantment, its best level and what is there beyond it, saved with the block. Holds ids and numbers only, never an
 * entity or a level (ADR-0007), and nothing ticks.
 */
public final class EnchantmentLibraryBlockEntity extends BlockEntity {

    private static final String TAG = "Library";
    private static final String SPARE = "LibrarySpare";
    private static final String EXPERIENCE = "Experience";

    private final LibraryStore store = new LibraryStore();
    /** Points put in by whoever used it, for whoever takes them out. */
    private int experience;

    public EnchantmentLibraryBlockEntity(BlockPos pos, BlockState state) {
        super(LibraryContent.BLOCK_ENTITY.get(), pos, state);
    }

    public LibraryStore store() {
        return store;
    }

    public int experience() {
        return experience;
    }

    public void setExperience(int points) {
        experience = Math.max(0, Math.min(points, StoredExperience.MOST));
        setChanged();
    }

    /**
     * The experience goes with the block when it is picked up and put down (the loot table copies it on to the item). As orbs on the ground the Scholar
     * rune would add its share to it every time.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (experience > 0) {
            components.set(LibraryContent.EXPERIENCE.get(), experience);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        experience = input.getOrDefault(LibraryContent.EXPERIENCE.get(), 0);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(EXPERIENCE);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag saved = new CompoundTag();
        store.view().forEach(saved::putInt);
        tag.put(TAG, saved);
        CompoundTag spare = new CompoundTag();
        store.view().keySet().stream().filter(id -> store.spare(id) > 0).forEach(id -> spare.putInt(id, store.spare(id)));
        if (!spare.isEmpty()) {
            tag.put(SPARE, spare);
        }
        if (experience > 0) {
            tag.putInt(EXPERIENCE, experience);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag saved = tag.getCompound(TAG);
        for (String id : saved.getAllKeys()) {
            store.set(id, saved.getInt(id));
            store.setSpare(id, tag.getCompound(SPARE).getInt(id));
        }
        experience = tag.getInt(EXPERIENCE);
    }
}
