package com.ascension.combat.client.weapon;

import com.ascension.combat.client.spectacle.HeartwoodDraw;
import com.ascension.combat.internal.CombatContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TieredItem;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Sterak's gauntlet seen from outside, with something small in its hand. The game holds a thing in the middle of a bare hand, and this fist is twice as
 * wide: a torch would be inside it from end to end. So a small flat thing is held a little further out.
 *
 * <p>The game puts a held thing where the arm is, and draws it in a layer of its own. One layer before that one moves the arm, which is drawn by then,
 * and one after it puts the arm back.
 */
final class WideFist extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /** In the arm's pixels: the fist ends 6.6 in front of the arm's middle, and a torch 6.1. */
    private static final float FURTHER = 4.0f;

    private final WideFist before;
    private final Vector3f rest = new Vector3f();
    private ModelPart moved;

    /** @param before the layer that moves the arm, for the one that puts it back; null for the first of the two */
    private WideFist(PlayerRenderer renderer, WideFist before) {
        super(renderer);
        this.before = before;
    }

    static void around(PlayerRenderer renderer) {
        try {
            List<RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>> layers =
                    ObfuscationReflectionHelper.getPrivateValue(LivingEntityRenderer.class, renderer, "layers");
            for (int i = 0; layers != null && i < layers.size(); i++) {
                if (layers.get(i) instanceof ItemInHandLayer) {
                    WideFist first = new WideFist(renderer, null);
                    layers.add(i, first);
                    layers.add(i + 2, new WideFist(renderer, first));
                    return;
                }
            }
        } catch (RuntimeException e) {
            // Only a torch inside a fist is lost by this.
            LogUtils.getLogger().warn("Things in the gauntlet's hand stay where the game holds them", e);
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partial,
            float age, float headYaw, float headPitch) {
        if (this.before != null) {
            this.before.putBack();
            return;
        }
        ItemStack held = player.getOffhandItem();
        if (held.isEmpty() || held.is(CombatContent.STERAKS_HARNESS.get()) || HeartwoodDraw.classic() || !WornRenderer.wears(player) || !small(held, player)) {
            return;
        }
        this.moved = player.getMainArm() == HumanoidArm.RIGHT ? getParentModel().leftArm : getParentModel().rightArm;
        this.rest.set(this.moved.x, this.moved.y, this.moved.z);
        Vector3f out = new Vector3f(0.0f, 0.0f, -FURTHER).rotate(new Quaternionf().rotationZYX(this.moved.zRot, this.moved.yRot, this.moved.xRot));
        this.moved.setPos(this.rest.x + out.x, this.rest.y + out.y, this.rest.z + out.z);
    }

    private void putBack() {
        if (this.moved != null) {
            this.moved.setPos(this.rest.x, this.rest.y, this.rest.z);
            this.moved = null;
        }
    }

    /** Flat, and not a tool, a bow or a shield: those reach out of the fist by themselves, and so does a block. */
    private static boolean small(ItemStack held, AbstractClientPlayer player) {
        return !(held.getItem() instanceof TieredItem) && !(held.getItem() instanceof ProjectileWeaponItem) && !(held.getItem() instanceof ShieldItem)
                && !Minecraft.getInstance().getItemRenderer().getModel(held, player.level(), player, player.getId()).isGui3d();
    }
}
