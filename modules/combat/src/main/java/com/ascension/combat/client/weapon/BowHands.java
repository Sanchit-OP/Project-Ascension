package com.ascension.combat.client.weapon;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The player's own arms on a 3D bow in first person (Sanchit, 2026-12-22). The game hides the arm that holds an item; behind a wide flat bow
 * nobody noticed, but a thin one floats. One hand is on the grip, and while the string is drawn the other is on the string.
 *
 * <p>The arms are placed as the eye sees them: each runs from a shoulder just out of view to a point on the bow, so they follow the bow
 * wherever the game moves it. They are the game's own arm models, with the player's skin.
 */
final class BowHands {
    private static final float SCALE = 0.72f;
    /** The hand on the string is close to the eye, where a full-sized one hides a third of the view. */
    private static final float STRING_SCALE = 0.42f;
    /** How far along the arm the bow sits in the fist, from the shoulder, in blocks before scaling. */
    private static final float FIST = 10.6f / 16.0f;

    private BowHands() {
    }

    /** @param side 1 when the bow is in the right hand, -1 when it is in the left */
    static void draw(WeaponModel model, PoseStack pose, MultiBufferSource buffers, int light, int side, float pull) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isInvisible() || model.grip() == null
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer arms)) {
            return;
        }
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
        Matrix4f bow = new Matrix4f(view).mul(pose.last().pose());
        arm(arms, player, view, bow.transformPosition(new Vector3f(model.grip()).div(16.0f)), new Vector3f(0.62f * side, -0.95f, 0.15f),
                SCALE, buffers, light, side);
        if (pull > 0.0f) {
            Vector3f string = new Vector3f(model.stringRest()).lerp(model.stringDrawn(), pull).div(16.0f);
            Vector3f hand = bow.transformPosition(string);
            hand.y -= 0.7f * (1.0f - Mth.clamp(pull / 0.12f, 0.0f, 1.0f)); // it reaches up as the draw begins
            // from the near edge of the view, so that it covers the string and not the target
            arm(arms, player, view, hand, new Vector3f(1.25f * side, -0.75f, 0.30f), STRING_SCALE, buffers, light, -side);
        }
    }

    /** One arm of the player's own from {@code shoulder} to {@code hand}, both as the eye sees them, with the gauntlet on it if it wears one. {@code view} is
     * what the game does to everything in the hand. */
    static void arm(PlayerRenderer arms, LocalPlayer player, Matrix4f view, Vector3f hand, Vector3f shoulder, float scale,
                            MultiBufferSource buffers, int light, int side) {
        Vector3f along = new Vector3f(hand).sub(shoulder).normalize();
        Vector3f across = new Vector3f(along).cross(0.0f, 0.0f, 1.0f).normalize();
        Vector3f through = new Vector3f(across).cross(along);
        Matrix4f place = new Matrix4f(new Matrix3f(across, along, through)).setTranslation(hand)
                .scale(scale)
                .translate(side * 6.0f / 16.0f, -FIST, 0.0f); // the arm model hangs beside the body: the right one at -6
        PoseStack pose = new PoseStack();
        pose.last().pose().set(new Matrix4f(view).invert().mul(place));
        pose.last().normal().set(new Matrix3f(pose.last().pose()).scale(1.0f / scale));
        if (side > 0) {
            arms.renderRightHand(pose, buffers, light, player);
            WornRenderer.overOwnArm(arms, pose, buffers, light, player, HumanoidArm.RIGHT);
        } else {
            arms.renderLeftHand(pose, buffers, light, player);
            WornRenderer.overOwnArm(arms, pose, buffers, light, player, HumanoidArm.LEFT);
        }
    }
}
