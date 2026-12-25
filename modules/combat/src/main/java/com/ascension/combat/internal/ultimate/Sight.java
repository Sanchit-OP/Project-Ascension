package com.ascension.combat.internal.ultimate;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Looks along a line for the first block in the way, a ship's as well. A ship's blocks are kept far away in the same world, and the mod that moves ships answers
 * a ray with the place where the block is kept, not with where it is seen. So a ship tells itself by an answer that cannot be, and how far away it is comes
 * from asking again with the line cut in half, and in half again. That needs nothing of that mod's.
 *
 * @param share how much of the line is free, 1 if all of it is
 * @param block what is in the way, or null
 * @param ship  whether that is a part of a ship
 */
public record Sight(double share, @Nullable BlockState block, boolean ship) {

    private static final Sight FREE = new Sight(1.0, null, false);
    private static final int HALVES = 9;

    public static Sight along(Level level, Vec3 from, Vec3 to, ClipContext.Block what, @Nullable Entity who) {
        double far = from.distanceTo(to);
        BlockHitResult hit = clip(level, from, to, what, who);
        if (far < 0.01 || hit.getType() == HitResult.Type.MISS) {
            return FREE;
        }
        double way = hit.getLocation().distanceTo(from);
        if (way <= far + 0.1) {
            return new Sight(Math.min(1.0, way / far), level.getBlockState(hit.getBlockPos()), false);
        }
        double free = 0.0;
        double met = 1.0;
        for (int i = 0; i < HALVES; i++) {
            double half = 0.5 * (free + met);
            if (clip(level, from, from.lerp(to, half), what, who).getType() == HitResult.Type.MISS) {
                free = half;
            } else {
                met = half;
            }
        }
        return new Sight(met, level.getBlockState(hit.getBlockPos()), true);
    }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to, ClipContext.Block what, @Nullable Entity who) {
        return level.clip(who == null ? new ClipContext(from, to, what, ClipContext.Fluid.NONE, CollisionContext.empty()) : new ClipContext(from, to, what, ClipContext.Fluid.NONE, who));
    }
}
