package com.ascension.combat.client.weapon;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.WornStacks;
import com.ascension.combat.client.spectacle.HeartwoodDraw;
import com.ascension.combat.client.spectacle.LifelineFlare;
import com.ascension.combat.internal.CombatContent;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Sterak's Harness on the hand that wears it: a gauntlet over the player's own forearm, whether the relic is held in the off hand or lies in a slot of its
 * own (see {@link WornStacks}). A layer on the player's renderer, so it follows every pose and every animation of that arm, and the other hand's weapon
 * is not touched. In first person it takes the place of the flat item the game would show there.
 *
 * <p>The shape is built by {@code tools/generate-worn-models.py} in the arm's own pixels, for a left arm; the right one gets its mirror image.
 */
public final class WornRenderer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final ResourceLocation GAUNTLET = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "steraks_harness");
    private static final ResourceLocation HOURGLASS = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "zonias_hourglass");
    /** The arm hangs one pixel to the side of its joint. */
    private static final float ARM_MIDDLE = 1.0f;
    /** The stone on the back of the hand, in the arm's pixels: where a flare comes from. */
    private static final Vector3f HEART = new Vector3f(3.4f, 9.4f, 0.0f);

    private WornRenderer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    static void addToPlayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new WornRenderer(renderer));
            }
        }
        WornArmour.addToEverybody(event);
    }

    private static Item harness() {
        return CombatContent.STERAKS_HARNESS.get();
    }

    /** Which arm shows it: the off arm when it is worn, or the main one for somebody who just holds it there. */
    private static HumanoidArm arm(AbstractClientPlayer player) {
        if (WornStacks.isWorn(player, harness())) {
            return player.getMainArm().getOpposite();
        }
        return player.getMainHandItem().is(harness()) ? player.getMainArm() : null;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partial,
            float age, float headYaw, float headPitch) {
        if (player.isInvisible() || player.isSpectator() || HeartwoodDraw.classic()) {
            return;
        }
        hangHourglass(pose, buffers, light, player);
        HumanoidArm arm = arm(player);
        if (arm == null) {
            return;
        }
        ModelPart part = arm == HumanoidArm.LEFT ? getParentModel().leftArm : getParentModel().rightArm;
        if (!part.visible) {
            return;
        }
        pose.pushPose();
        part.translateAndRotate(pose);
        draw(pose, buffers, light, player, arm);
        Vector3f heart = pose.last().pose().transformPosition(heart(arm));
        LifelineFlare.light(buffers, new PoseStack().last(), Minecraft.getInstance().gameRenderer.getMainCamera(), player, new Vec3(heart), 1.0f);
        pose.popPose();
    }

    /** The hourglass out of the relic slot hangs at the front of the belt, on the off side. In the hand the item itself shows it. */
    private void hangHourglass(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player) {
        Item hourglass = CombatContent.ZONIAS_HOURGLASS.get();
        if (!WornStacks.isWorn(player, hourglass) || player.getOffhandItem().is(hourglass) || !getParentModel().body.visible) {
            return;
        }
        WeaponModel model = WeaponModels.INSTANCE.get(HOURGLASS);
        if (model == null) {
            return;
        }
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.translate((player.getMainArm() == HumanoidArm.RIGHT ? 2.7f : -2.7f) / 16.0f, 12.4f / 16.0f, -4.4f / 16.0f);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0f));       // a body's y runs down, an item's up
        pose.scale(0.36f, 0.36f, 0.36f);
        pose.translate(-0.5f, -0.5f, -0.5f);
        model = WornMesh.seenFrom(model, pose.last());
        WornMesh.send(model, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture())), light, true, 0.0f, -1, false);
        WornMesh.send(model, pose.last(), buffers.getBuffer(RenderType.eyes(model.glowTexture())), LightTexture.FULL_BRIGHT, true, 0.0f, -1, true);
        pose.popPose();
    }

    private static Vector3f heart(HumanoidArm arm) {
        float x = HEART.x() + ARM_MIDDLE;
        return new Vector3f(arm == HumanoidArm.LEFT ? x : -x, HEART.y(), HEART.z()).div(16.0f);
    }

    /** On an arm whose joint the pose is at. */
    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm arm) {
        WeaponModel model = WeaponModels.WORN.get(GAUNTLET);
        if (model == null) {
            return;
        }
        model = WornMesh.seenFrom(model, pose.last());
        send(model, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture())), light, arm, -1, false);
        float heat = LifelineFlare.heat(player);
        int glow = Math.round(255.0f * Math.min(1.0f, 0.55f + 0.45f * heat));
        send(model, pose.last(), buffers.getBuffer(RenderType.eyes(model.glowTexture())), LightTexture.FULL_BRIGHT, arm, FastColor.ARGB32.color(255, glow, glow, glow),
                true);
        if (heat > 0.02f) {
            // The whole of it glows from within, as metal does out of a fire.
            int red = Math.round(255.0f * Math.min(1.0f, heat));
            send(model, pose.last(), buffers.getBuffer(RenderType.eyes(model.texture())), LightTexture.FULL_BRIGHT, arm,
                    FastColor.ARGB32.color(255, red, red * 2 / 5, red * 3 / 10), false);
        }
    }

    private static void send(WeaponModel model, PoseStack.Pose pose, VertexConsumer out, int light, HumanoidArm arm, int colour, boolean onlyLit) {
        WornMesh.send(model, pose, out, light, arm == HumanoidArm.LEFT, ARM_MIDDLE, colour, onlyLit);
    }

    /** After the game or {@link BowHands} has drawn the player's arm in first person: the gauntlet over it, if that arm wears one. */
    static void overOwnArm(PlayerRenderer arms, PoseStack pose, MultiBufferSource buffers, int light, LocalPlayer player, HumanoidArm arm) {
        if (HeartwoodDraw.classic() || arm != arm(player)) {
            return;
        }
        pose.pushPose();
        (arm == HumanoidArm.LEFT ? arms.getModel().leftArm : arms.getModel().rightArm).translateAndRotate(pose);
        draw(pose, buffers, light, player, arm);
        if (LifelineFlare.heat(player) > 0.02f) {
            // The flare faces the eye, and a hand is drawn in the eye's own space: go there, and undo what the game will do to it.
            Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
            Vector3f heart = new Matrix4f(view).mul(pose.last().pose()).transformPosition(heart(arm));
            PoseStack own = new PoseStack();
            own.last().pose().set(view.invert());
            LifelineFlare.inHand(buffers, own.last(), player, heart);
        }
        pose.popPose();
    }

    /** First person: the arm that wears it is held up the way the game holds an empty hand, instead of a flat picture of the item. */
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || HeartwoodDraw.classic() || player.isInvisible() || player.isScoping()) {
            return;
        }
        boolean main = event.getHand() == InteractionHand.MAIN_HAND;
        ItemStack held = event.getItemStack();
        boolean worn = !main && held.isEmpty() && WornStacks.isWorn(player, harness());
        if (!worn && !held.is(harness())
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer arms)) {
            return;
        }
        event.setCanceled(true);
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        raise(pose, arm == HumanoidArm.RIGHT ? 1.0f : -1.0f, event.getSwingProgress(), event.getEquipProgress());
        if (arm == HumanoidArm.RIGHT) {
            arms.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        } else {
            arms.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
        }
        if (main && arm != arm(player)) {
            // Two of them, one on each hand: the layer above only knows of one.
            pose.pushPose();
            (arm == HumanoidArm.LEFT ? arms.getModel().leftArm : arms.getModel().rightArm).translateAndRotate(pose);
            draw(pose, event.getMultiBufferSource(), event.getPackedLight(), player, arm);
            pose.popPose();
        } else {
            overOwnArm(arms, pose, event.getMultiBufferSource(), event.getPackedLight(), player, arm);
        }
        pose.popPose();
    }

    /** Where the game puts a bare hand, a little lower and further out, because this one is twice as wide. */
    private static void raise(PoseStack pose, float side, float swing, float lowered) {
        float root = Mth.sqrt(swing);
        pose.translate(side * (-0.3f * Mth.sin(root * Mth.PI) + 0.70f), 0.4f * Mth.sin(root * Mth.TWO_PI) - 0.66f - lowered * 0.6f,
                -0.4f * Mth.sin(swing * Mth.PI) - 0.78f);
        pose.mulPose(Axis.YP.rotationDegrees(side * 45.0f));
        pose.mulPose(Axis.YP.rotationDegrees(side * Mth.sin(root * Mth.PI) * 70.0f));
        pose.mulPose(Axis.ZP.rotationDegrees(side * Mth.sin(swing * swing * Mth.PI) * -20.0f));
        pose.translate(-side, 3.6f, 3.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(side * 120.0f));
        pose.mulPose(Axis.XP.rotationDegrees(200.0f));
        pose.mulPose(Axis.YP.rotationDegrees(side * -135.0f));
        pose.translate(side * 5.6f, 0.0f, 0.0f);
    }
}
