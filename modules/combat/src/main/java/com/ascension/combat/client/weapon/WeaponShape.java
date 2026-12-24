package com.ascension.combat.client.weapon;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Any weapon at all, taken out of its item and laid along one line from its butt (0) to its tip (1), so that a copy of it can stand anywhere in the world at any
 * size. Our own weapons come from their {@link WeaponModel}; anything else, a stone sword or another mod's hammer, is drawn once into a notebook instead of
 * the screen and measured there: its longest line is the weapon's length, and the end further up in its picture is the tip.
 *
 * <p>Large faces are cut into small ones, so that a copy can glow hotter towards its tip, or come apart from one end. It holds numbers and pictures' names only.
 */
public final class WeaponShape {

    /** For each corner: place (3), place in the picture (2), the way it faces (3), and its own colour. */
    private static final int CORNER = 9;
    private static final int QUAD = CORNER * 4;
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/white.png");

    /** One kind of drawing. {@code added}: light of the weapon's own. {@code picture}: what gives the glow its holes, or null for a shape without any. */
    private record Layer(RenderType type, boolean added, boolean hot, ResourceLocation picture, float[] quads) {
    }

    /**
     * How one copy is drawn.
     *
     * @param light  the light that falls on it
     * @param from   where it begins: what lies nearer the butt than this is not there
     * @param tint   what its own colours are multiplied with, or 0 for no body at all, only the glow
     * @param colour the glow's colour
     * @param butt   how hot the butt is, 0 to 1
     * @param tip    how hot the tip is
     * @param edge   how hot the edge is where it is coming together or apart
     */
    public record Look(int light, float from, int tint, int colour, float butt, float tip, float edge) {
    }

    private final List<Layer> layers;

    private WeaponShape(List<Layer> layers) {
        this.layers = layers;
    }

    /** {@code simple}: with fewer faces, for one of several copies. */
    public static WeaponShape of(ItemStack stack, boolean simple) {
        WeaponModel model = WeaponModels.INSTANCE.get(stack.getItem());
        List<Layer> raw = new ArrayList<>();
        if (model != null) {
            WeaponModel chosen = simple && model.far() != null ? model.far() : model;
            raw.add(new Layer(RenderType.entityCutoutNoCull(chosen.texture()), false, true, null, corners(chosen, false)));
            if (chosen.glowTexture() != null) {
                raw.add(new Layer(AddedLight.of(chosen.glowTexture()), true, false, null, corners(chosen, true)));
            }
        } else {
            raw.addAll(written(stack, ItemDisplayContext.NONE));
        }
        return new WeaponShape(laidOut(raw, simple ? 0.2f : 0.09f));
    }

    /** How far the point of a weapon is from the hand that holds it, in blocks as a player's hand has it: measured on what the game draws there. */
    public static float reach(ItemStack stack) {
        float far = 0.0f;
        for (Layer layer : written(stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
            for (int i = 0; i < layer.quads.length; i += CORNER) {
                far = Math.max(far, layer.quads[i + 1] * 0.985f - layer.quads[i + 2] * 0.174f); // a weapon leans ten degrees out of the hand
            }
        }
        return far * 0.9375f;
    }

    private static float[] corners(WeaponModel model, boolean onlyLit) {
        float[] quads = model.quads();
        FloatArrayList out = new FloatArrayList();
        for (int quad = 0, i = 0; i < quads.length; quad++, i += WeaponModel.QUAD_FLOATS) {
            if (model.isOnlyDrawn(quad) || onlyLit && model.isUnlit(quad)) {
                continue;
            }
            for (int o = i; o < i + 20; o += 5) {
                add(out, quads[o] / 16.0f, quads[o + 1] / 16.0f, quads[o + 2] / 16.0f, quads[o + 3], quads[o + 4], quads[i + 20], quads[i + 21], quads[i + 22], -1);
            }
        }
        return out.toFloatArray();
    }

    private static void add(FloatArrayList out, float x, float y, float z, float u, float v, float nx, float ny, float nz, int colour) {
        out.add(x);
        out.add(y);
        out.add(z);
        out.add(u);
        out.add(v);
        out.add(nx);
        out.add(ny);
        out.add(nz);
        out.add(Float.intBitsToFloat(colour));
    }

    // --- any other item: drawn into a notebook ---

    private static List<Layer> written(ItemStack stack, ItemDisplayContext where) {
        Minecraft mc = Minecraft.getInstance();
        ItemStack plain = stack.copyWithCount(1);
        plain.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        Map<RenderType, Notebook> books = new LinkedHashMap<>();
        MultiBufferSource source = type -> books.computeIfAbsent(type, any -> new Notebook());
        mc.getItemRenderer().renderStatic(plain, where, LightTexture.pack(8, 8), OverlayTexture.NO_OVERLAY, new PoseStack(), source, mc.level, 0);
        boolean flat = !mc.getItemRenderer().getModel(plain, mc.level, null, 0).isCustomRenderer();
        List<Layer> out = new ArrayList<>();
        books.forEach((type, book) -> {
            if (type.mode() == VertexFormat.Mode.QUADS && book.corners.size() >= QUAD) {
                out.add(new Layer(type, false, flat, flat ? TextureAtlas.LOCATION_BLOCKS : null, book.corners.toFloatArray()));
            }
        });
        return out;
    }

    private static final class Notebook implements VertexConsumer {
        private final FloatArrayList corners = new FloatArrayList();
        private int at = -CORNER;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            at += CORNER;
            add(corners, x, y, z, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f, -1);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            corners.set(at + 8, Float.intBitsToFloat(alpha << 24 | red << 16 | green << 8 | blue));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            corners.set(at + 3, u);
            corners.set(at + 4, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            corners.set(at + 5, x);
            corners.set(at + 6, y);
            corners.set(at + 7, z);
            return this;
        }
    }

    // --- measuring ---

    private static List<Layer> laidOut(List<Layer> raw, float largest) {
        float[] body = raw.isEmpty() ? new float[0] : raw.getFirst().quads;
        if (body.length == 0) {
            return List.of();
        }
        Vector3f axis = longest(body);
        Vector3f thick = Math.abs(axis.z()) > 0.9f ? new Vector3f(1.0f, 0.0f, 0.0f) : new Vector3f(0.0f, 0.0f, 1.0f);
        thick.sub(new Vector3f(axis).mul(axis.dot(thick))).normalize();
        Vector3f wide = new Vector3f(axis).cross(thick);
        float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        Vector3f[] ways = {wide, axis, thick};
        for (int i = 0; i < body.length; i += CORNER) {
            for (int w = 0; w < 3; w++) {
                float along = body[i] * ways[w].x() + body[i + 1] * ways[w].y() + body[i + 2] * ways[w].z();
                low[w] = Math.min(low[w], along);
                high[w] = Math.max(high[w], along);
            }
        }
        float size = Math.max(1.0e-3f, high[1] - low[1]);
        float[] zero = {(low[0] + high[0]) / 2.0f, low[1], (low[2] + high[2]) / 2.0f};
        List<Layer> out = new ArrayList<>();
        for (Layer layer : raw) {
            float[] q = layer.quads.clone();
            for (int i = 0; i < q.length; i += CORNER) {
                float x = q[i];
                float y = q[i + 1];
                float z = q[i + 2];
                float nx = q[i + 5];
                float ny = q[i + 6];
                float nz = q[i + 7];
                for (int w = 0; w < 3; w++) {
                    q[i + w] = (x * ways[w].x() + y * ways[w].y() + z * ways[w].z() - zero[w]) / size;
                    q[i + 5 + w] = nx * ways[w].x() + ny * ways[w].y() + nz * ways[w].z();
                }
            }
            out.add(new Layer(layer.type, layer.added, layer.hot, layer.picture, cut(q, largest)));
        }
        return out;
    }

    /** The line along which the most of it lies, pointing up and to the right as in the item's picture. */
    private static Vector3f longest(float[] q) {
        double[] mean = new double[3];
        int n = q.length / CORNER;
        for (int i = 0; i < q.length; i += CORNER) {
            for (int w = 0; w < 3; w++) {
                mean[w] += q[i + w] / n;
            }
        }
        double[][] spread = new double[3][3];
        for (int i = 0; i < q.length; i += CORNER) {
            for (int a = 0; a < 3; a++) {
                for (int b = 0; b < 3; b++) {
                    spread[a][b] += (q[i + a] - mean[a]) * (q[i + b] - mean[b]);
                }
            }
        }
        double[] way = {0.6, 0.79, 0.13};
        for (int turn = 0; turn < 40; turn++) {
            double[] next = new double[3];
            double length = 0.0;
            for (int a = 0; a < 3; a++) {
                next[a] = spread[a][0] * way[0] + spread[a][1] * way[1] + spread[a][2] * way[2];
                length += next[a] * next[a];
            }
            if (length < 1.0e-18) {
                break;
            }
            for (int a = 0; a < 3; a++) {
                way[a] = next[a] / Math.sqrt(length);
            }
        }
        Vector3f axis = new Vector3f((float) way[0], (float) way[1], (float) way[2]).normalize();
        return axis.x() * 0.4f + axis.y() < 0.0f ? axis.negate() : axis;
    }

    /** Every face longer than {@code largest} becomes several. */
    private static float[] cut(float[] q, float largest) {
        FloatArrayList out = new FloatArrayList(q.length);
        for (int i = 0; i < q.length; i += QUAD) {
            int along = pieces(q, i, 0, 1, largest);
            int across = pieces(q, i, 1, 2, largest);
            for (int a = 0; a < along; a++) {
                for (int b = 0; b < across; b++) {
                    corner(out, q, i, (float) a / along, (float) b / across);
                    corner(out, q, i, (float) (a + 1) / along, (float) b / across);
                    corner(out, q, i, (float) (a + 1) / along, (float) (b + 1) / across);
                    corner(out, q, i, (float) a / along, (float) (b + 1) / across);
                }
            }
        }
        return out.toFloatArray();
    }

    private static int pieces(float[] q, int i, int one, int other, float largest) {
        float length = 0.0f;
        for (int w = 0; w < 3; w++) {
            float d = q[i + one * CORNER + w] - q[i + other * CORNER + w];
            length += d * d;
        }
        return Mth.clamp(Mth.ceil(Mth.sqrt(length) / largest - 0.2f), 1, 16);
    }

    private static void corner(FloatArrayList out, float[] q, int i, float s, float t) {
        for (int k = 0; k < CORNER - 1; k++) {
            float near = Mth.lerp(s, q[i + k], q[i + CORNER + k]);
            float far = Mth.lerp(s, q[i + 3 * CORNER + k], q[i + 2 * CORNER + k]);
            out.add(Mth.lerp(t, near, far));
        }
        out.add(q[i + 8]);
    }

    // --- drawing ---

    /** Whether it is an ordinary item, made of its little picture: it has no light of its own, and dark on dark it is only a black shape. */
    public boolean ofPicture() {
        return !layers.isEmpty() && layers.getFirst().picture != null;
    }

    public boolean isEmpty() {
        return layers.isEmpty();
    }

    /**
     * Draws one copy.
     *
     * @param tip    where its tip is, seen from the camera
     * @param along  the way from its butt to its tip, of length one
     * @param side   roughly where its flat side's width goes
     * @param length how long it is, in blocks
     */
    public void draw(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 tip, Vec3 along, Vec3 side, float length, Look look) {
        Vec3 wide = side.subtract(along.scale(side.dot(along))).normalize();
        Vec3 thick = wide.cross(along);
        float[] m = {(float) wide.x * length, (float) along.x * length, (float) thick.x * length, (float) tip.x, (float) wide.y * length, (float) along.y * length,
            (float) thick.y * length, (float) tip.y, (float) wide.z * length, (float) along.z * length, (float) thick.z * length, (float) tip.z};
        Vector3f up = pose.normal().transform(new Vector3f(0.0f, 1.0f, 0.0f));
        for (Layer layer : layers) {
            if (look.tint != 0) {
                body(buffers.getBuffer(layer.type), pose, layer, m, look, wide, along, thick);
                if (layer.picture != null && buffers instanceof MultiBufferSource.BufferSource kept) {
                    kept.endBatch(); // or the item's faces may be drawn last, over their own glow
                }
            }
            if (layer.hot && Math.max(look.edge, Math.max(look.butt, look.tip)) > 0.01f) {
                boolean holes = layer.picture != null;
                glow(buffers.getBuffer(holes ? AddedLight.withHoles(layer.picture) : AddedLight.of(WHITE)), pose, layer, m, look, up, holes);
            }
        }
    }

    private static void body(VertexConsumer out, PoseStack.Pose pose, Layer layer, float[] m, Look look, Vec3 wide, Vec3 along, Vec3 thick) {
        float[] q = layer.quads;
        org.joml.Matrix4f at = pose.pose();
        Vector3f facing = new Vector3f();
        int light = layer.added ? LightTexture.FULL_BRIGHT : look.light;
        for (int i = 0; i < q.length; i += QUAD) {
            if (middle(q, i) < look.from) {
                continue;
            }
            facing.set((float) (wide.x * q[i + 5] + along.x * q[i + 6] + thick.x * q[i + 7]), (float) (wide.y * q[i + 5] + along.y * q[i + 6] + thick.y * q[i + 7]),
                    (float) (wide.z * q[i + 5] + along.z * q[i + 6] + thick.z * q[i + 7]));
            pose.normal().transform(facing);
            for (int o = i; o < i + QUAD; o += CORNER) {
                int tint = look.tint;
                if (layer.picture != null) {
                    // An item's picture is often nearly white, and light added to white is not seen: the metal itself takes the colour, and shines by it.
                    float heat = Mth.clamp(heat(look, q[o + 1]) * 1.25f, 0.0f, 1.0f);
                    tint = times(tint, net.minecraft.util.FastColor.ARGB32.lerp(heat, -1, look.colour | 0xFF000000));
                }
                put(out, at, q, o, m, times(Float.floatToRawIntBits(q[o + 8]), tint), light, facing, q[o + 3], q[o + 4]);
            }
        }
    }

    private static void glow(VertexConsumer out, PoseStack.Pose pose, Layer layer, float[] m, Look look, Vector3f up, boolean holes) {
        float[] q = layer.quads;
        org.joml.Matrix4f at = pose.pose();
        for (int i = 0; i < q.length; i += QUAD) {
            if (middle(q, i) < look.from) {
                continue;
            }
            for (int o = i; o < i + QUAD; o += CORNER) {
                put(out, at, q, o, m, holes ? spare(hot(look.colour, heat(look, q[o + 1]))) : hot(look.colour, heat(look, q[o + 1])), LightTexture.FULL_BRIGHT, up, holes ? q[o + 3] : 0.5f, holes ? q[o + 4] : 0.5f);
            }
        }
    }

    /** The same faint light, but as a brighter one that is more see-through: a shader pack's haze, which comes on top, is then as faint as it is. */
    private static int spare(int colour) {
        int red = colour >> 16 & 255;
        int green = colour >> 8 & 255;
        int blue = colour & 255;
        float solid = Math.max(red, Math.max(green, blue)) / 85.0f;
        if (solid >= 1.0f) {
            return colour;
        }
        float more = 1.0f / Math.max(solid, 0.02f);
        return Math.round(255.0f * solid) << 24 | Math.round(Math.min(255.0f, red * more)) << 16 | Math.round(Math.min(255.0f, green * more)) << 8 | Math.round(Math.min(255.0f, blue * more));
    }

    /** How hot it is at this share of its length. */
    private static float heat(Look look, float along) {
        float y = Mth.clamp(along, 0.0f, 1.0f);
        float heat = Mth.lerp(y * y * (3.0f - 2.0f * y), look.butt, look.tip);
        return look.edge > 0.0f ? Math.max(heat, look.edge * (1.0f - Mth.clamp((y - look.from) / 0.14f, 0.0f, 1.0f))) : heat;
    }

    private static float middle(float[] q, int i) {
        return (q[i + 1] + q[i + 1 + CORNER] + q[i + 1 + 2 * CORNER] + q[i + 1 + 3 * CORNER]) / 4.0f;
    }

    private static void put(VertexConsumer out, org.joml.Matrix4f at, float[] q, int o, float[] m, int colour, int light, Vector3f facing, float u, float v) {
        float px = q[o];
        float py = q[o + 1] - 1.0f;
        float pz = q[o + 2];
        float x = m[0] * px + m[1] * py + m[2] * pz + m[3];
        float y = m[4] * px + m[5] * py + m[6] * pz + m[7];
        float z = m[8] * px + m[9] * py + m[10] * pz + m[11];
        out.addVertex(at.m00() * x + at.m10() * y + at.m20() * z + at.m30(), at.m01() * x + at.m11() * y + at.m21() * z + at.m31(),
                at.m02() * x + at.m12() * y + at.m22() * z + at.m32(), colour, u, v, OverlayTexture.NO_OVERLAY, light, facing.x(), facing.y(), facing.z());
    }

    private static int times(int one, int other) {
        return net.minecraft.util.FastColor.ARGB32.multiply(one, other);
    }

    /** A colour as hot as this: dark, then itself, then nearly white. */
    public static int hot(int colour, float heat) {
        float body = Mth.clamp(heat, 0.0f, 1.0f);
        float white = Mth.clamp((heat - 0.6f) / 0.6f, 0.0f, 0.85f) * 255.0f;
        int red = Math.min(255, Math.round((colour >> 16 & 255) * body + white));
        int green = Math.min(255, Math.round((colour >> 8 & 255) * body + white));
        int blue = Math.min(255, Math.round((colour & 255) * body + white));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** Places on it, from the butt to the tip, each as {width, length, thickness} in shares of its length: for a shape made of points of light. */
    public float[][] points(int count, RandomSource random) {
        float[] q = layers.isEmpty() ? new float[0] : layers.getFirst().quads;
        float[][] out = new float[q.length == 0 ? 0 : count][];
        for (int i = 0; i < out.length; i++) {
            // The best of several tries in this stretch of it: far from the middle line, so that the points draw its outline.
            float wanted = (i + 0.5f) / count;
            float[] best = null;
            float worth = -Float.MAX_VALUE;
            for (int turn = 0; turn < 60; turn++) {
                int o = random.nextInt(q.length / CORNER) * CORNER;
                float here = Math.abs(q[o]) * 1.6f * (i % 2 == 0 == q[o] > 0.0f ? 1.0f : 0.2f) - 6.0f * Math.abs(q[o + 1] - wanted);
                if (here > worth) {
                    worth = here;
                    best = new float[] {q[o], q[o + 1], q[o + 2]};
                }
            }
            out[i] = best;
        }
        return out;
    }

    /** Where such a point lies on a copy drawn with {@link #draw}. */
    public static Vec3 place(float[] point, Vec3 tip, Vec3 along, Vec3 side, float length) {
        Vec3 wide = side.subtract(along.scale(side.dot(along))).normalize();
        return tip.add(wide.scale(point[0] * length)).add(along.scale((point[1] - 1.0f) * length)).add(wide.cross(along).scale(point[2] * length));
    }
}
