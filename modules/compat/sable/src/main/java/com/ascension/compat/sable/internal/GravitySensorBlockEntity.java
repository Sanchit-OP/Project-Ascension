package com.ascension.compat.sable.internal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What a {@link GravitySensorBlock} gives out now, and the least it may give. */
public final class GravitySensorBlockEntity extends BlockEntity {

    private int output;
    private int floor;
    /** Loaded and not looked at the world yet: a ship may have brought the plate somewhere else. */
    private boolean fresh = true;

    GravitySensorBlockEntity(BlockPos pos, BlockState state) {
        super(SableContent.GRAVITY_SENSOR_ENTITY.get(), pos, state);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, GravitySensorBlockEntity sensor) {
        if (sensor.fresh) {
            sensor.fresh = false;
            ((GravitySensorBlock) state.getBlock()).refresh(level, pos, state);
        }
    }

    int output() {
        return output;
    }

    void setOutput(int output) {
        this.output = output;
        setChanged();
    }

    int floor() {
        return floor;
    }

    void setFloor(int floor) {
        this.floor = floor;
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        output = Mth.clamp(tag.getInt("output"), 0, 15);
        floor = Mth.clamp(tag.getInt("floor"), 0, GravitySensorBlock.HIGHEST_FLOOR);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("output", output);
        tag.putInt("floor", floor);
    }
}
