package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.Radiance;
import com.ascension.combat.internal.ultimate.Sight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The top of the ground round a place, block by block, so that a mark can lie on steps and slopes and not cut through them. Looked at once, then numbers only.
 * Aboard a ship it is the deck, as one level.
 */
final class Ground {

    private static final int UP = 3;
    private static final int DOWN = 5;
    private static final float LIFT = 0.035f;

    /** Where it was looked at. */
    final Vec3 middle;
    final double reach;
    private final int x0;
    private final int z0;
    private final int side;
    /** The height of each column, or NaN where there is no ground within reach. */
    private final double[] tops;
    /** What the deck is made of if the middle stands on a ship, or null. */
    @Nullable private final BlockState deck;
    private double deckTop;

    Ground(ClientLevel level, Vec3 middle, double reach) {
        this.middle = middle;
        this.reach = reach;
        x0 = Mth.floor(middle.x - reach);
        z0 = Mth.floor(middle.z - reach);
        side = Mth.floor(middle.x + reach) - x0 + 2;
        tops = new double[side * side];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                tops[x * side + z] = top(level, at, x0 + x, middle.y, z0 + z);
            }
        }
        deck = deck(level);
    }

    /** With no block of the world just under the middle, looks whether it is a ship that is there. */
    @Nullable
    private BlockState deck(ClientLevel level) {
        double own = tops[(Mth.floor(middle.x) - x0) * side + Mth.floor(middle.z) - z0];
        if (own > middle.y - 0.4) {
            return null;
        }
        Vec3 over = middle.add(0.0, 0.7, 0.0);
        Sight down = Sight.along(level, over, middle.add(0.0, -1.3, 0.0), ClipContext.Block.COLLIDER, null);
        if (!down.ship()) {
            return null;
        }
        deckTop = over.y - 2.0 * down.share();
        for (int i = 0; i < tops.length; i++) {
            tops[i] = tops[i] > deckTop ? tops[i] : deckTop;
        }
        return down.block();
    }

    boolean isDeck() {
        return deck != null;
    }

    /** What it is made of here. */
    BlockState block(ClientLevel level, double x, double z) {
        double y = at(x, z);
        return deck != null && y <= deckTop ? deck : level.getBlockState(BlockPos.containing(x, y - 0.1, z));
    }

    /** The top of the highest block with room over it, from a little above {@code y} to some way below; NaN if there is none. */
    static double top(ClientLevel level, BlockPos.MutableBlockPos at, int x, double y, int z) {
        int start = Mth.floor(y + 0.01);
        boolean free = false;
        for (int by = start + UP; by >= start - DOWN; by--) {
            at.set(x, by, z);
            BlockState state = level.getBlockState(at);
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) {
                free = true;
            } else if (free) {
                return by + shape.max(Direction.Axis.Y);
            }
        }
        return Double.NaN;
    }

    /** The height of the ground here, or the middle's own if there is none. */
    double at(double x, double z) {
        int cx = Mth.floor(x) - x0;
        int cz = Mth.floor(z) - z0;
        double top = cx < 0 || cz < 0 || cx >= side || cz >= side ? Double.NaN : tops[cx * side + cz];
        return Double.isNaN(top) ? middle.y : top;
    }

    /** Lays a picture on it: its middle on this ground's middle, {@code radius} from there to its edge, turned by {@code turn}. */
    void lay(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera, ResourceLocation picture, float radius, float turn, int colour) {
        if (!Lights.isDark(colour) && radius > 0.05f) {
            lay(buffers.getBuffer(AddedLight.of(picture)), pose, camera, radius, turn, colour);
        }
    }

    /** Lays something dark on it, under a light that comes after ({@link Lights#shade}). */
    void shade(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera, ResourceLocation picture, float radius, float strength) {
        if (strength > 0.02f && radius > 0.05f) {
            lay(buffers.getBuffer(AddedLight.shade(picture)), pose, camera, radius, 0.0f, Math.round(Math.min(1.0f, strength) * 255.0f) << 24 | 0x08070A);
            if (buffers instanceof MultiBufferSource.BufferSource kept) {
                kept.endBatch();
            }
        }
    }

    private void lay(VertexConsumer out, PoseStack.Pose pose, Vec3 camera, float radius, float turn, int colour) {
        double wide = Math.min(reach, radius);
        float cos = Mth.cos(turn) / (2.0f * radius);
        float sin = Mth.sin(turn) / (2.0f * radius);
        for (int cx = 0; cx < side; cx++) {
            double from = Math.max(x0 + cx, middle.x - wide);
            double to = Math.min(x0 + cx + 1, middle.x + wide);
            if (from >= to) {
                continue;
            }
            for (int cz = 0; cz < side; cz++) {
                double near = Math.max(z0 + cz, middle.z - wide);
                double far = Math.min(z0 + cz + 1, middle.z + wide);
                double top = tops[cx * side + cz];
                if (near >= far || Double.isNaN(top)) {
                    continue;
                }
                float y = (float) (top - camera.y) + LIFT;
                corner(out, pose, camera, from, y, near, cos, sin, colour);
                corner(out, pose, camera, from, y, far, cos, sin, colour);
                corner(out, pose, camera, to, y, far, cos, sin, colour);
                corner(out, pose, camera, to, y, near, cos, sin, colour);
            }
        }
    }

    private void corner(VertexConsumer out, PoseStack.Pose pose, Vec3 camera, double x, float y, double z, float cos, float sin, int colour) {
        float dx = (float) (x - middle.x);
        float dz = (float) (z - middle.z);
        Radiance.vertex(out, pose, (float) (x - camera.x), y, (float) (z - camera.z), Mth.clamp(0.5f + dx * cos - dz * sin, 0.0f, 1.0f),
                Mth.clamp(0.5f + dx * sin + dz * cos, 0.0f, 1.0f), colour);
    }
}
