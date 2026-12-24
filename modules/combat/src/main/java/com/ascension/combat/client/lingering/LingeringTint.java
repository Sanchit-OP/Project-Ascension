package com.ascension.combat.client.lingering;

import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The faint breath of colour on a body at a beat: its own skin once more, in the kind's colour and very dim, added to what is there. Nothing is laid over
 * the skin, so nothing of it is hidden. A mob another library draws has no such layer and shows its motes only.
 */
final class LingeringTint<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private LingeringTint(RenderLayerParent<T, M> parent) {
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
            living.addLayer(new LingeringTint(living));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partial,
            float age, float headYaw, float headPitch) {
        if (LingeringLook.nobodyBreathes() || entity.isInvisible()) {
            return;
        }
        int breath = LingeringLook.breath(entity.getId(), entity.getBbHeight(), partial);
        if (breath != 0) {
            getParentModel().renderToBuffer(pose, buffers.getBuffer(AddedLight.withHoles(getTextureLocation(entity))), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, breath);
        }
    }
}
