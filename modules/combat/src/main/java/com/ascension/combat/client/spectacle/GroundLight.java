package com.ascension.combat.client.spectacle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/**
 * Gold light that falls on the blocks round a place: each face the light can reach is drawn once more in its own picture, tinted gold, brighter where
 * it is nearer and turned towards the light, and added to what is there. The world's own light is not touched, so no chunk is ever rebuilt for it.
 *
 * <p>The light spreads through open cells from where it stands, so it does not come through a wall. What it found is kept and only looked up again when
 * the light has moved or a second has passed. One of these belongs to one light, and holds numbers and a place, never the level.
 */
final class GroundLight {

    private static final int REACH_CELLS = 5;
    private static final int SIDE = REACH_CELLS * 2 + 1;
    /** Each block face is cut in three by three near the light and in two by two further off, so the light falls off in small steps and not in whole blocks. */
    private static final int CUTS = 3;
    private static final int CUTS_FAR = 2;
    private static final float NEAR = 2.2f;
    /** What is darker than this nobody sees, and it is most of the area. */
    private static final float FAINTEST = 0.035f;
    private static final int VERTEX = 8;
    private static final float REBUILD_TICKS = 20.0f;
    private static final double MOVED_SQR = 1.0 / (16.0 * 16.0);
    /** Lifted this far off the block, so the two do not fight for the same place. */
    private static final float LIFT = 0.006f;

    /** When any of them last looked. */
    private static float lastBuilt;

    private Vec3 builtFor;
    private float builtAt;
    private float builtReach;
    private float[] vertices = new float[0];

    void render(ClientLevel level, MultiBufferSource buffers, PoseStack.Pose pose, Vec3 camera, Vec3 light, float reach, float strength, float now) {
        if (strength <= 0.01f) {
            return;
        }
        boolean stale = Math.abs(now - this.builtAt) > REBUILD_TICKS && now != lastBuilt; // several lights look again one after another, never in one frame
        if (this.builtFor == null || this.builtFor.distanceToSqr(light) > MOVED_SQR || stale || Math.abs(this.builtReach - reach) > 0.05f) {
            lastBuilt = now;
            this.vertices = build(level, light, Math.min(reach, REACH_CELLS));
            this.builtFor = light;
            this.builtAt = now;
            this.builtReach = reach;
        }
        if (this.vertices.length == 0) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(Radiance.added(TextureAtlas.LOCATION_BLOCKS));
        float dx = (float) (this.builtFor.x - camera.x);
        float dy = (float) (this.builtFor.y - camera.y);
        float dz = (float) (this.builtFor.z - camera.z);
        float full = strength * 255.0f;
        float[] all = this.vertices;
        org.joml.Matrix4f at = pose.pose();
        Vector3f up = pose.normal().transform(new Vector3f(0.0f, 1.0f, 0.0f));
        for (int i = 0; i < all.length; i += VERTEX) {
            int colour = FastColor.ARGB32.color(255, Math.min(255, (int) (all[i + 5] * full)), Math.min(255, (int) (all[i + 6] * full)),
                    Math.min(255, (int) (all[i + 7] * full)));
            float x = all[i] + dx;
            float y = all[i + 1] + dy;
            float z = all[i + 2] + dz;
            buffer.addVertex(at.m00() * x + at.m10() * y + at.m20() * z + at.m30(), at.m01() * x + at.m11() * y + at.m21() * z + at.m31(),
                    at.m02() * x + at.m12() * y + at.m22() * z + at.m32(), colour, all[i + 3], all[i + 4], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT,
                    up.x(), up.y(), up.z());
        }
    }

    private static float[] build(ClientLevel level, Vec3 light, float reach) {
        FloatArrayList out = new FloatArrayList();
        BlockPos middle = BlockPos.containing(light);
        BitSet seen = new BitSet(SIDE * SIDE * SIDE);
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(middle);
        seen.set(index(middle, middle));
        double far = (reach + 0.9) * (reach + 0.9);
        while (!open.isEmpty()) {
            BlockPos cell = open.poll();
            BlockState here = level.getBlockState(cell);
            if (!here.isAir()) {
                light(level, here, cell, null, light, reach, out);
            }
            for (Direction way : Direction.values()) {
                BlockPos next = cell.relative(way);
                if (next.distToCenterSqr(light) > far) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (state.isSolidRender(level, next)) {
                    light(level, state, next, way.getOpposite(), light, reach, out);
                } else if (inside(next, middle) && !seen.get(index(next, middle))) {
                    seen.set(index(next, middle));
                    open.add(next);
                }
            }
        }
        return out.toFloatArray();
    }

    private static boolean inside(BlockPos at, BlockPos middle) {
        return Math.abs(at.getX() - middle.getX()) <= REACH_CELLS && Math.abs(at.getY() - middle.getY()) <= REACH_CELLS
                && Math.abs(at.getZ() - middle.getZ()) <= REACH_CELLS;
    }

    private static int index(BlockPos at, BlockPos middle) {
        return ((at.getX() - middle.getX() + REACH_CELLS) * SIDE + at.getY() - middle.getY() + REACH_CELLS) * SIDE + at.getZ() - middle.getZ() + REACH_CELLS;
    }

    /** One face of a full block, or with no face everything a smaller block shows. */
    private static void light(ClientLevel level, BlockState state, BlockPos at, Direction face, Vec3 light, float reach, FloatArrayList out) {
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        ModelData data = model.getModelData(level, at, state, ModelData.EMPTY);
        RandomSource random = RandomSource.create();
        Vec3 shift = state.getOffset(level, at);
        float ox = (float) (at.getX() + shift.x - light.x);
        float oy = (float) (at.getY() + shift.y - light.y);
        float oz = (float) (at.getZ() + shift.z - light.z);
        for (int side = -1; side < 6; side++) {
            Direction way = side < 0 ? null : Direction.from3DDataValue(side);
            if (face != null && way != face) {
                continue;
            }
            random.setSeed(state.getSeed(at));
            List<BakedQuad> quads = model.getQuads(state, way, random, data, null);
            for (BakedQuad quad : quads) {
                float red = Radiance.RED;
                float green = Radiance.GREEN;
                float blue = Radiance.BLUE;
                if (quad.isTinted()) {
                    int tint = mc.getBlockColors().getColor(state, level, at, quad.getTintIndex());
                    red *= FastColor.ARGB32.red(tint) / 255.0f;
                    green *= FastColor.ARGB32.green(tint) / 255.0f;
                    blue *= FastColor.ARGB32.blue(tint) / 255.0f;
                }
                cut(quad, ox, oy, oz, reach, red, green, blue, out);
            }
        }
    }

    private static void cut(BakedQuad quad, float ox, float oy, float oz, float reach, float red, float green, float blue, FloatArrayList out) {
        int[] raw = quad.getVertices();
        int stride = raw.length / 4;
        float[] x = new float[4];
        float[] y = new float[4];
        float[] z = new float[4];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            x[i] = Float.intBitsToFloat(raw[i * stride]) + ox;
            y[i] = Float.intBitsToFloat(raw[i * stride + 1]) + oy;
            z[i] = Float.intBitsToFloat(raw[i * stride + 2]) + oz;
            u[i] = Float.intBitsToFloat(raw[i * stride + 4]);
            v[i] = Float.intBitsToFloat(raw[i * stride + 5]);
        }
        Vector3f normal = new Vector3f(x[1] - x[0], y[1] - y[0], z[1] - z[0]).cross(x[2] - x[0], y[2] - y[0], z[2] - z[0]);
        if (normal.lengthSquared() < 1.0e-9f) {
            return;
        }
        normal.normalize();
        // The light is at nought: a face looks at it when its normal points back the way it came.
        if (-(normal.x() * (x[0] + x[2]) + normal.y() * (y[0] + y[2]) + normal.z() * (z[0] + z[2])) <= 0.0f) {
            return;
        }
        boolean large = Math.abs(x[0] - x[2]) + Math.abs(y[0] - y[2]) + Math.abs(z[0] - z[2]) > 0.8f;
        float cx = (x[0] + x[2]) / 2.0f;
        float cy = (y[0] + y[2]) / 2.0f;
        float cz = (z[0] + z[2]) / 2.0f;
        int cuts = !large ? 1 : cx * cx + cy * cy + cz * cz < NEAR * NEAR ? CUTS : CUTS_FAR;
        int row = cuts + 1;
        float[] grid = new float[row * row * 6];
        float brightest = 0.0f;
        for (int a = 0; a < row; a++) {
            for (int b = 0; b < row; b++) {
                int at = (a * row + b) * 6;
                float s = (float) a / cuts;
                float t = (float) b / cuts;
                float px = mix(x, s, t) + normal.x() * LIFT;
                float py = mix(y, s, t) + normal.y() * LIFT;
                float pz = mix(z, s, t) + normal.z() * LIFT;
                float distance = (float) Math.sqrt(px * px + py * py + pz * pz);
                float facing = Math.max(0.0f, -(normal.x() * px + normal.y() * py + normal.z() * pz) / Math.max(distance, 0.05f));
                float left = Math.max(0.0f, 1.0f - distance / reach);
                float bright = left * left * (0.25f + 0.75f * facing);
                brightest = Math.max(brightest, bright);
                grid[at] = px;
                grid[at + 1] = py;
                grid[at + 2] = pz;
                grid[at + 3] = mix(u, s, t);
                grid[at + 4] = mix(v, s, t);
                grid[at + 5] = bright;
            }
        }
        if (brightest < FAINTEST) {
            return;
        }
        for (int a = 0; a < cuts; a++) {
            for (int b = 0; b < cuts; b++) {
                int[] corners = {a * row + b, a * row + b + 1, (a + 1) * row + b + 1, (a + 1) * row + b};
                if (grid[corners[0] * 6 + 5] + grid[corners[1] * 6 + 5] + grid[corners[2] * 6 + 5] + grid[corners[3] * 6 + 5] < FAINTEST * 2.0f) {
                    continue;
                }
                for (int corner : corners) {
                    int at = corner * 6;
                    float bright = grid[at + 5];
                    out.add(grid[at]);
                    out.add(grid[at + 1]);
                    out.add(grid[at + 2]);
                    out.add(grid[at + 3]);
                    out.add(grid[at + 4]);
                    out.add(red * bright);
                    out.add(green * bright);
                    out.add(blue * bright);
                }
            }
        }
    }

    /** Between the four corners: {@code t} runs from the first to the second, {@code s} from that edge to the other one. */
    private static float mix(float[] corner, float s, float t) {
        float near = corner[0] + (corner[1] - corner[0]) * t;
        float off = corner[3] + (corner[2] - corner[3]) * t;
        return near + (off - near) * s;
    }
}
