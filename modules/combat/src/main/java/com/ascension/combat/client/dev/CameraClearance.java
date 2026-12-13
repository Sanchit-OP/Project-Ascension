package com.ascension.combat.client.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How far the camera is from the blocks around it, for {@link CameraPath}: the nearest solid block to a point (anything
 * with a collision shape, measured to the shape itself, so a slab or a fence is as thin as it looks), whether a point is
 * inside one, and how far a point can see along each axis. Reads the client's level; holds nothing.
 */
final class CameraClearance {

    /** The nearest solid block to a point, and how far it is (0 when the point is inside it). */
    record Near(double distance, BlockPos pos, BlockState state) {
        String describe() {
            return this.state == null ? "nothing solid within " + RADIUS + " blocks"
                    : String.format("%.2f blocks from %s at %d %d %d", this.distance,
                            BuiltInRegistries.BLOCK.getKey(this.state.getBlock()), this.pos.getX(), this.pos.getY(), this.pos.getZ());
        }
    }

    /** How far around a point to look for the nearest block. */
    static final int RADIUS = 3;

    private CameraClearance() {
    }

    static Near nearest(Level level, Vec3 point) {
        BlockPos centre = BlockPos.containing(point);
        Near best = new Near(Double.MAX_VALUE, null, null);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dy = -RADIUS; dy <= RADIUS; dy++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    pos.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    for (AABB box : state.getCollisionShape(level, pos).toAabbs()) {
                        double d = distance(box.move(pos), point);
                        if (d < best.distance()) {
                            best = new Near(d, pos.immutable(), state);
                        }
                    }
                }
            }
        }
        return best;
    }

    /** The solid block whose shape holds {@code point}, or null. */
    static Near inside(Level level, Vec3 point) {
        BlockPos pos = BlockPos.containing(point);
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        for (AABB box : state.getCollisionShape(level, pos).toAabbs()) {
            if (box.move(pos).contains(point)) {
                return new Near(0, pos, state);
            }
        }
        return null;
    }

    /** Free distance from {@code point} along {@code direction} (a unit axis), up to {@code max}, in tenths of a block. */
    static double free(Level level, Vec3 point, Vec3 direction, double max) {
        for (double d = 0; d <= max; d += 0.1) {
            if (inside(level, point.add(direction.scale(d))) != null) {
                return d;
            }
        }
        return max;
    }

    private static double distance(AABB box, Vec3 p) {
        double dx = Math.max(0, Math.max(box.minX - p.x, p.x - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - p.y, p.y - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - p.z, p.z - box.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
