package com.ascension.compat.sable.internal;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import org.jetbrains.annotations.Nullable;

/**
 * The seat somebody aboard a ship sits in. A fixed one is its block's place in the ship's own storage, which is the same in every world; one
 * on a turning Create part (a bearing, a pulley) is its place on that part, and the part's id, which it keeps through a crossing.
 */
record Seat(BlockPos block, @Nullable UUID turning) {

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("block", NbtUtils.writeBlockPos(block));
        if (turning != null) {
            tag.putUUID("turning", turning);
        }
        return tag;
    }

    @Nullable
    static Seat load(CompoundTag tag) {
        return NbtUtils.readBlockPos(tag, "block").map(block -> new Seat(block, tag.hasUUID("turning") ? tag.getUUID("turning") : null)).orElse(null);
    }
}
