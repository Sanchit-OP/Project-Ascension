package com.ascension.combat.client.weapon;

import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a held weapon from its {@link WeaponModel}: the model with its texture, lit like any
 * entity, then the same model again with its glow texture through the "eyes" render type, which
 * adds full-bright light and so stays lit in the dark. The item's model JSON parents
 * {@code builtin/entity} for its display transforms; by the time this runs the pose is already in
 * the item's own frame (0..1 is one block), so model pixels are divided by 16.
 *
 * <p>One instance serves every weapon, made on first use (by then the game's renderers exist).
 *
 * <p>This is not told who holds the stack. The game asks a bow's item properties about its holder right before it draws the bow, so they leave
 * the draw here ({@link #holdBow}): two plain values, asked for again for every bow, and never the holder.
 */
public final class WeaponRenderer extends BlockEntityWithoutLevelRenderer {
    private static WeaponRenderer instance;
    /** Past this many blocks a weapon is drawn from its simpler mesh. */
    private static final float FAR = 7.0f;
    private static float bowPull;
    private static boolean bowReady;
    private static float awake;

    /** Working space for one weapon at a time, kept so that nothing is made each frame. Only the render thread draws. */
    private float[] placed = new float[0];
    private final Vector3f normal = new Vector3f();

    private static boolean classic;

    private WeaponRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static WeaponRenderer get() {
        if (instance == null) {
            instance = new WeaponRenderer();
        }
        return instance;
    }

    /** Draws the box models that three weapons had until 2026-12-23, to compare; a dev client's {@code /classic} turns it on. */
    public static void showClassic(boolean on) {
        classic = on;
    }

    /** How far the bow about to be drawn on screen is pulled back, 0 to 1, and whether its charged shot is ready. */
    public static void holdBow(float pull, boolean ready) {
        bowPull = pull;
        bowReady = ready;
    }

    /** How awake the weapon about to be drawn is, 0 to 1: its quiet light gives way to its strong one, if it has one ({@link WeaponWake}). */
    public static void wake(float amount) {
        awake = amount;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        WeaponModel old = classic ? WeaponModels.INSTANCE.getClassic(stack.getItem()) : null;
        WeaponModel model = old != null ? old : WeaponModels.INSTANCE.get(stack.getItem());
        if (model == null) {
            return;
        }
        if (!model.isMesh()) {
            drawModel(model, pose, buffers, light, overlay);
        } else {
            boolean isFar = model.far() != null && distanceSquared(pose.last().pose()) > FAR * FAR;
            drawMesh(isFar ? model.far() : model, stack, pose, buffers, light, overlay);
            if (context.firstPerson()) {
                BowHands.draw(model, pose, buffers, light, context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ? 1 : -1, bowPull);
            }
        }
    }

    /** From the eye: everything in the world is drawn around it. */
    private static float distanceSquared(Matrix4f at) {
        return at.m30() * at.m30() + at.m31() * at.m31() + at.m32() * at.m32();
    }

    private void drawMesh(WeaponModel model, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        place(model, pose.last(), bowPull);
        RenderType body = RenderType.entityCutoutNoCull(model.texture());
        send(model, ItemRenderer.getFoilBuffer(buffers, body, true, stack.hasFoil()), light, overlay, false, 1.0f);
        ResourceLocation glow = bowReady ? model.readyGlowTexture() : model.glowTexture();
        ResourceLocation strong = awake > 0.0f ? model.awakeGlowTexture() : null;
        if (glow != null) {
            send(model, buffers.getBuffer(AddedLight.of(glow)), LightTexture.FULL_BRIGHT, overlay, true, strong == null ? 1.0f : 1.0f - awake);
        }
        if (strong != null) {
            send(model, buffers.getBuffer(AddedLight.of(strong)), LightTexture.FULL_BRIGHT, overlay, true, awake);
        }
    }

    /**
     * Works out where every corner goes, somewhere between at rest and fully drawn, once for both passes. Vertex by vertex through the pose, as
     * the boxes are drawn, forty bows cost 14 ms a frame.
     */
    private void place(WeaponModel model, PoseStack.Pose pose, float pull) {
        float[] rest = model.quads();
        float[] drawn = model.drawnQuads();
        if (placed.length < rest.length) {
            placed = new float[rest.length];
        }
        Matrix4f at = pose.pose();
        for (int i = 0; i < rest.length; i += WeaponModel.QUAD_FLOATS) {
            for (int o = i; o < i + 20; o += 5) {
                float x = Mth.lerp(pull, rest[o], drawn[o]) / 16f;
                float y = Mth.lerp(pull, rest[o + 1], drawn[o + 1]) / 16f;
                float z = Mth.lerp(pull, rest[o + 2], drawn[o + 2]) / 16f;
                placed[o] = at.m00() * x + at.m10() * y + at.m20() * z + at.m30();
                placed[o + 1] = at.m01() * x + at.m11() * y + at.m21() * z + at.m31();
                placed[o + 2] = at.m02() * x + at.m12() * y + at.m22() * z + at.m32();
            }
            normal.set(Mth.lerp(pull, rest[i + 20], drawn[i + 20]), Mth.lerp(pull, rest[i + 21], drawn[i + 21]),
                    Mth.lerp(pull, rest[i + 22], drawn[i + 22]));
            pose.normal().transform(normal);
            float length = normal.length();
            if (length > 1.0e-6f) {
                normal.div(length);
            }
            placed[i + 20] = normal.x;
            placed[i + 21] = normal.y;
            placed[i + 22] = normal.z;
        }
    }

    private void send(WeaponModel model, VertexConsumer out, int light, int overlay, boolean onlyLit, float strength) {
        float[] uv = model.quads();
        int colour = 0xFF000000 | Math.round(strength * 255.0f) * 0x010101;
        boolean atRest = bowPull <= 0.0f;
        for (int quad = 0, i = 0; i < uv.length; quad++, i += WeaponModel.QUAD_FLOATS) {
            if (onlyLit && model.isUnlit(quad) || atRest && model.isOnlyDrawn(quad)) {
                continue;
            }
            for (int o = i; o < i + 20; o += 5) {
                out.addVertex(placed[o], placed[o + 1], placed[o + 2], colour, uv[o + 3], uv[o + 4], overlay, light,
                        placed[i + 20], placed[i + 21], placed[i + 22]);
            }
        }
    }

    /** The model in the pose's frame (model pixels / 16): texture pass, then the glow pass. */
    private static void drawModel(WeaponModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(model, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture())), light, overlay);
        if (model.glowTexture() != null) {
            draw(model, pose.last(), buffers.getBuffer(AddedLight.of(model.glowTexture())),
                    LightTexture.FULL_BRIGHT, overlay);
        }
    }

    private static void draw(WeaponModel model, PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
        float[] q = model.quads();
        for (int i = 0; i < q.length; i += WeaponModel.QUAD_FLOATS) {
            float nx = q[i + 20], ny = q[i + 21], nz = q[i + 22];
            for (int v = 0; v < 4; v++) {
                int o = i + v * 5;
                out.addVertex(pose, q[o] / 16f, q[o + 1] / 16f, q[o + 2] / 16f)
                        .setColor(255, 255, 255, 255)
                        .setUv(q[o + 3], q[o + 4])
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(pose, nx, ny, nz);
            }
        }
    }
}
