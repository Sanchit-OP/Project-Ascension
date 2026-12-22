package com.ascension.combat.client.weapon;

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
    private static float bowPull;
    private static boolean bowReady;

    private WeaponRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static WeaponRenderer get() {
        if (instance == null) {
            instance = new WeaponRenderer();
        }
        return instance;
    }

    /** How far the bow about to be drawn on screen is pulled back, 0 to 1, and whether its charged shot is ready. */
    public static void holdBow(float pull, boolean ready) {
        bowPull = pull;
        bowReady = ready;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        WeaponModel model = WeaponModels.INSTANCE.get(stack.getItem());
        if (model == null) {
            return;
        }
        if (model.drawnQuads() == model.quads()) {
            drawModel(model, pose, buffers, light, overlay);
        } else {
            drawBow(model, stack, pose, buffers, light, overlay);
        }
    }

    private static void drawBow(WeaponModel model, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        RenderType body = RenderType.entityCutoutNoCull(model.texture());
        drawPulled(model, pose.last(), ItemRenderer.getFoilBuffer(buffers, body, true, stack.hasFoil()), light, overlay, false);
        ResourceLocation glow = bowReady ? model.readyGlowTexture() : model.glowTexture();
        if (glow != null) {
            drawPulled(model, pose.last(), buffers.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT, overlay, true);
        }
    }

    /** The mesh somewhere between at rest and fully drawn. */
    private static void drawPulled(WeaponModel model, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, boolean onlyLit) {
        float[] rest = model.quads();
        float[] drawn = model.drawnQuads();
        float pull = bowPull;
        for (int quad = 0, i = 0; i < rest.length; quad++, i += WeaponModel.QUAD_FLOATS) {
            if (onlyLit && model.isUnlit(quad) || pull <= 0.0f && model.isOnlyDrawn(quad)) {
                continue;
            }
            float nx = Mth.lerp(pull, rest[i + 20], drawn[i + 20]);
            float ny = Mth.lerp(pull, rest[i + 21], drawn[i + 21]);
            float nz = Mth.lerp(pull, rest[i + 22], drawn[i + 22]);
            for (int o = i; o < i + 20; o += 5) {
                out.addVertex(pose, Mth.lerp(pull, rest[o], drawn[o]) / 16f, Mth.lerp(pull, rest[o + 1], drawn[o + 1]) / 16f,
                                Mth.lerp(pull, rest[o + 2], drawn[o + 2]) / 16f)
                        .setColor(255, 255, 255, 255)
                        .setUv(rest[o + 3], rest[o + 4])
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(pose, nx, ny, nz);
            }
        }
    }

    /** The model in the pose's frame (model pixels / 16): texture pass, then the glow pass. */
    private static void drawModel(WeaponModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(model, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture())), light, overlay);
        if (model.glowTexture() != null) {
            draw(model, pose.last(), buffers.getBuffer(RenderType.eyes(model.glowTexture())),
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
