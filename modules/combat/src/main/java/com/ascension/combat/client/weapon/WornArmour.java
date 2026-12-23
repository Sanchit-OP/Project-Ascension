package com.ascension.combat.client.weapon;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.HeartwoodDraw;
import com.ascension.combat.internal.CombatContent;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * The thirteen legendaries worn as armour, as shapes of their own instead of a picture on the game's armour boxes, on whoever wears them: a player, an
 * armour stand, a zombie that picked them up. Each hangs on the parts of the body it covers and moves with them. {@code tools/generate-worn-models.py}
 * builds them; {@code /classic} in a dev client shows the boxes again.
 */
public final class WornArmour<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {

    /** Tells the game to draw nothing of its own for one of these. */
    static final IClientItemExtensions NO_BOXES = new IClientItemExtensions() {
        @Override
        public Model getGenericArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
            return isOurs(wearer, stack) ? Nothing.MODEL : IClientItemExtensions.super.getGenericArmorModel(wearer, stack, slot, original);
        }
    };

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    /** One arm hangs one pixel to the side of its joint. */
    private static final float ARM_MIDDLE = 1.0f;

    /** The ids of an item's pieces, so that none is put together while drawing. */
    private record Pieces(ResourceLocation head, ResourceLocation body, ResourceLocation arm, ResourceLocation leg) {
    }

    private static final Map<Item, Pieces> PIECES = new IdentityHashMap<>();

    /** Made only once there is a game to draw in. */
    private static final class Nothing {
        private static final Model MODEL = new Model(RenderType::entityCutoutNoCull) {
            @Override
            public void renderToBuffer(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int colour) {
            }
        };
    }

    private WornArmour(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    static List<Item> items() {
        return List.of(CombatContent.PROTEAN_MASK.get(), CombatContent.EDGE_OF_NIGHT.get(), CombatContent.GARGOYLE_STONEPLATE.get(), CombatContent.GUARDIAN_WING.get(),
                CombatContent.ROCKETBELT.get(), CombatContent.COLLECTORS_PANTS.get(), CombatContent.UNENDING_DESPAIR.get(), CombatContent.MERCURY_TREADS.get(),
                CombatContent.NINJA_TABI.get(), CombatContent.SWIFTY.get(), CombatContent.BERSERKERS_GREAVES.get(), CombatContent.WIZARDS_AGONY.get(),
                CombatContent.TASTED_BLOOD.get());
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // the renderer's own entity and model types are not known here; the model's kind is asked below
    static void addToEverybody(EntityRenderersEvent.AddLayers event) {
        PIECES.clear();
        for (Item item : items()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            PIECES.put(item, new Pieces(id.withSuffix("_head"), id.withSuffix("_body"), id.withSuffix("_arm"), id.withSuffix("_leg")));
        }
        for (EntityType<?> type : event.getEntityTypes()) {
            addTo(event.getRenderer(type));
        }
        for (var skin : event.getSkins()) {
            addTo(event.getSkin(skin));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(EntityRenderer<?> renderer) {
        if (renderer instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel) {
            living.addLayer(new WornArmour(living));
        }
    }

    /** A child's body has other proportions, so a young zombie keeps the boxes. */
    private static boolean isOurs(LivingEntity wearer, ItemStack stack) {
        return !HeartwoodDraw.classic() && !wearer.isBaby() && PIECES.containsKey(stack.getItem());
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T wearer, float limbSwing, float limbSwingAmount, float partial, float age,
            float headYaw, float headPitch) {
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (stack.isEmpty() || !isOurs(wearer, stack)) {
                continue;
            }
            Pieces pieces = PIECES.get(stack.getItem());
            M body = getParentModel();
            hang(pieces.head(), body.head, true, 0.0f, wearer, pose, buffers, light);
            hang(pieces.body(), body.body, true, 0.0f, wearer, pose, buffers, light);
            hang(pieces.arm(), body.leftArm, true, ARM_MIDDLE, wearer, pose, buffers, light);
            hang(pieces.arm(), body.rightArm, false, ARM_MIDDLE, wearer, pose, buffers, light);
            hang(pieces.leg(), body.leftLeg, true, 0.0f, wearer, pose, buffers, light);
            hang(pieces.leg(), body.rightLeg, false, 0.0f, wearer, pose, buffers, light);
        }
    }

    private static void hang(ResourceLocation piece, ModelPart part, boolean left, float middle, LivingEntity wearer, PoseStack pose,
            MultiBufferSource buffers, int light) {
        WeaponModel model = WeaponModels.WORN.get(piece);
        // A mod that hides a player's arm or head, as first person bodies do, hides what is worn on it. An armour stand's hidden arms still wear their sleeves.
        if (model == null || wearer instanceof Player && !part.visible) {
            return;
        }
        pose.pushPose();
        part.translateAndRotate(pose);
        model = WornMesh.seenFrom(model, pose.last());
        WornMesh.send(model, pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(model.texture())), light, left, middle, -1, false);
        WornMesh.send(model, pose.last(), buffers.getBuffer(AddedLight.of(model.glowTexture())), LightTexture.FULL_BRIGHT, left, middle, -1, true);
        pose.popPose();
    }
}
