package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The wings of Guardian's Wing: two of them, of golden feathers, that close round the statue as the killing blow lands and spread as its wearer rises.
 * Each feather goes between two places, one arched over the shoulders and held round the body, open in front, and one fanned out behind it.
 */
final class GoldWings {

    static final float RISE_TICKS = 20.0f;
    private static final float CLOSE_TICKS = 9.0f;
    private static final float OPEN_TICKS = 8.0f;

    private static final ResourceLocation FEATHER =
            ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/radiance/feather.png");
    /** Long feathers, then two shorter rows laid over their roots. */
    private static final int[] ROWS = {13, 11, 9};
    private static final float[] LENGTH = {1.0f, 0.62f, 0.36f};
    private static final int BENDS = 4;

    private GoldWings() {
    }

    /** {@code risenFor} is negative while the stasis lasts. */
    static void render(MultiBufferSource.BufferSource buffers, PoseStack stack, Vec3 feet, float bodyYaw, float size, float age, float risenFor) {
        float open = risenFor < 0.0f
                ? 1.0f - SpectacleMath.easeOut(SpectacleMath.clamp(age / CLOSE_TICKS))
                : SpectacleMath.easeOut(SpectacleMath.clamp(risenFor / OPEN_TICKS));
        float here = risenFor < 0.0f
                ? SpectacleMath.easeOut(SpectacleMath.clamp(age / 4.0f))
                : 1.0f - SpectacleMath.clamp((risenFor - 12.0f) / (RISE_TICKS - 12.0f));
        if (here <= 0.0f) {
            return;
        }
        stack.pushPose();
        stack.translate(feet.x, feet.y, feet.z);
        stack.mulPose(Axis.YP.rotationDegrees(-bodyYaw)); // the way they face is now +z
        stack.scale(size, size, size);
        for (boolean glow : new boolean[] {false, true}) {
            VertexConsumer buffer = buffers.getBuffer(glow ? Radiance.added(FEATHER) : RenderType.entityCutoutNoCull(FEATHER));
            float flash = SpectacleMath.clamp(risenFor < 0.0f ? 1.0f - age / 8.0f : 1.0f - risenFor / 10.0f);
            int colour = glow ? Radiance.shade((0.2f + 0.6f * flash) * here) : -1;
            for (int side = -1; side <= 1; side += 2) {
                for (int row = 0; row < ROWS.length; row++) {
                    for (int i = 0; i < ROWS[row]; i++) {
                        feather(buffer, stack.last(), side, row, (i + 0.5f) / ROWS[row], open, here, colour);
                    }
                }
            }
        }
        stack.popPose();
    }

    private static void feather(VertexConsumer buffer, PoseStack.Pose pose, int side, int row, float along, float open, float here, int colour) {
        // Closed: an arch over the shoulders, from the spine (along 0) round to the side (along 1). The front stays open, so the statue shows between them.
        float turn = Mth.lerp(along, 166.0f, 58.0f) * Mth.DEG_TO_RAD;
        float round = 0.40f + 0.42f * Mth.sin(along * Mth.HALF_PI) + 0.03f * row;
        Vector3f closedRoot = new Vector3f(side * Mth.sin(turn) * round, 1.42f + 0.86f * Mth.sin(along * Mth.PI * 0.72f) - 0.04f * row, Mth.cos(turn) * round);
        float tilt = 0.10f + 0.24f * along;
        Vector3f closedWay = new Vector3f(side * Mth.sin(turn) * tilt, -1.0f, Mth.cos(turn) * tilt).normalize();
        Vector3f closedFlat = new Vector3f(side * Mth.cos(turn), 0.0f, -Mth.sin(turn));

        // Open: fanned out behind the shoulders, from hanging down by the back to pointing up and away.
        float arm = along * 1.05f;
        Vector3f openRoot = new Vector3f(side * (0.14f + arm * 0.95f), 1.42f + 0.62f * Mth.sin(along * 1.9f) - 0.02f * row, -0.24f - 0.12f * along - 0.03f * row);
        float lift = Mth.lerp(along * along * 0.55f + along * 0.45f, -78.0f, 34.0f) * Mth.DEG_TO_RAD;
        Vector3f openWay = new Vector3f(side * Mth.cos(lift), Mth.sin(lift), -0.16f).normalize();
        Vector3f openFlat = new Vector3f(side * -Mth.sin(lift), Mth.cos(lift), 0.0f);

        Vector3f root = closedRoot.lerp(openRoot, open);
        Vector3f way = closedWay.lerp(openWay, open).normalize();
        Vector3f flat = closedFlat.lerp(openFlat, open);
        flat.sub(new Vector3f(way).mul(flat.dot(way))).normalize();
        Vector3f face = new Vector3f(flat).cross(way).mul(side);

        float length = LENGTH[row] * Mth.lerp(open, 1.16f + 0.52f * Mth.sin(along * Mth.PI * 0.8f), 0.85f + 0.75f * along) * here;
        float half = (row == 0 ? 0.115f : 0.1f) * (1.0f + 0.35f * open) * here;
        for (int bend = 0; bend < BENDS; bend++) {
            float from = (float) bend / BENDS;
            float to = (float) (bend + 1) / BENDS;
            corner(buffer, pose, root, way, flat, face, length, half, from, -1.0f, colour);
            corner(buffer, pose, root, way, flat, face, length, half, to, -1.0f, colour);
            corner(buffer, pose, root, way, flat, face, length, half, to, 1.0f, colour);
            corner(buffer, pose, root, way, flat, face, length, half, from, 1.0f, colour);
        }
    }

    /** One corner of a feather: {@code down} from root to tip, {@code across} from one edge to the other. It curves away a little towards the tip. */
    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Vector3f root, Vector3f way, Vector3f flat, Vector3f face, float length, float half,
            float down, float across, int colour) {
        float bow = 0.07f * down * down * length;
        float x = root.x() + way.x() * length * down + flat.x() * half * across + face.x() * bow;
        float y = root.y() + way.y() * length * down + flat.y() * half * across + face.y() * bow;
        float z = root.z() + way.z() * length * down + flat.z() * half * across + face.z() * bow;
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(across * 0.5f + 0.5f, down).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, face.x(), face.y(), face.z());
    }
}
