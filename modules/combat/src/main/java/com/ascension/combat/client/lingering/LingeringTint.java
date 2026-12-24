package com.ascension.combat.client.lingering;

import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The faint breath of colour on a body at a beat: its own skin once more, in the kind's colour and very dim, added to what is there. Nothing is laid over
 * the skin, so nothing of it is hidden. A mob another library draws has no such layer and shows its motes only.
 *
 * <p>Light added this way is as strong as the skin is light: what is a breath on a zombie's shirt cannot be seen on a Warden, and what shows on a Warden is a
 * flash on a pig. So how much is added follows from how dark the skin is. It is looked at once, at the first beat on it.
 */
final class LingeringTint<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private static final float USUAL = 0.17f;
    /** Skins by name, until the next reload of the resources. */
    private static final Object2FloatOpenHashMap<ResourceLocation> STRENGTHS = new Object2FloatOpenHashMap<>();

    private LingeringTint(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    static void addToEveryMob(EntityRenderersEvent.AddLayers event) {
        STRENGTHS.clear();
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
        int color = LingeringLook.breathOn(entity.getId());
        if (color != -1) {
            ResourceLocation skin = getTextureLocation(entity);
            float strength = STRENGTHS.computeIfAbsent(skin, LingeringTint::strengthOn) * LingeringLook.breath(entity.getId(), partial);
            getParentModel().renderToBuffer(pose, buffers.getBuffer(AddedLight.withHoles(skin)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    LingeringLook.dimmed(color, strength));
        }
    }

    /** 0.17 on a zombie, about twice that on the Netherite Monstrosity, 0.6 on a Warden. From the middle one of the skin's greys: a few glowing dots do not count. */
    private static float strengthOn(Object name) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open((ResourceLocation) name); NativeImage skin = NativeImage.read(in)) {
            int[] greys = Arrays.stream(skin.getPixelsRGBA()).filter(pixel -> (pixel >>> 24) > 25)
                    .map(pixel -> (30 * (pixel & 255) + 59 * (pixel >> 8 & 255) + 11 * (pixel >> 16 & 255)) / 100).sorted().toArray();
            if (greys.length == 0) {
                return USUAL;
            }
            float middle = Math.max(greys[greys.length / 2], 5) / 255.0f;
            return Mth.clamp(0.0337f / (middle * Mth.sqrt(middle)), 0.07f, 0.6f);
        } catch (IOException nobodysPicture) {
            return USUAL; // a player's skin, which comes from the network
        }
    }
}
