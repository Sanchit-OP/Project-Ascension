package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Dark veins over a corrupted target's skin, further along with every step of its stacks. A layer on the game's own mob renderer, so it moves with
 * the body and fits any mob drawn that way; a mob another library draws gets no veins and still has its ring of thorns.
 */
final class CorruptionVeins<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation[] VEINS = new ResourceLocation[5];
    private static final ResourceLocation[] LIGHT = new ResourceLocation[5];

    static {
        for (int stage = 1; stage < VEINS.length; stage++) {
            VEINS[stage] = ThornMesh.texture("veins_" + stage);
            LIGHT[stage] = ThornMesh.texture("veins_" + stage + "_glow");
        }
    }

    private CorruptionVeins(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    static void addToEveryMob(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            addTo(event.getRenderer(type));
        }
        for (var skin : event.getSkins()) {
            addTo(event.getSkin(skin));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // the renderer's own entity and model types are not known here, and the layer needs neither
    private static void addTo(EntityRenderer<?> renderer) {
        if (renderer instanceof LivingEntityRenderer living) {
            living.addLayer(new CorruptionVeins(living));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partial,
            float age, float headYaw, float headPitch) {
        int stage = CorruptionMarks.veinStage(entity.getId());
        if (stage == 0 || entity.isInvisible()) {
            return;
        }
        float now = SpectacleClient.now(partial);
        float bright = (1.0f - CorruptionMarks.wilt(entity.getId(), now)) * (0.75f + 0.25f * (float) Math.sin(now * 0.25f));
        int shade = (int) (255.0f * bright);
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(VEINS[stage])), light,
                LivingEntityRenderer.getOverlayCoords(entity, 0.0f));
        getParentModel().renderToBuffer(pose, buffers.getBuffer(AddedLight.of(LIGHT[stage])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color(255, shade, shade, shade));
    }
}
