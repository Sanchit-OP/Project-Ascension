package com.ascension.combat.client.weapon;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatContent;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Wires the held-weapon models: loads {@link WeaponModels} on resource reload and gives the
 * weapons one client extension each, through which {@link WeaponRenderer} draws them. The renderer
 * only runs for an item whose model JSON parents {@code builtin/entity}; until a weapon is
 * remodelled that way, its old model still shows. Held like any sword: animating the holder is an
 * animation mod's job (ascension-compat-bettercombat). Client mod bus only.
 */
@EventBusSubscriber(modid = AscensionCombat.MOD_ID, value = Dist.CLIENT)
public final class WeaponClient {
    /** The extension every held weapon uses. */
    public static final IClientItemExtensions RENDERED = new IClientItemExtensions() {
        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            return WeaponRenderer.get();
        }
    };

    private WeaponClient() {
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(WeaponModels.INSTANCE);
    }

    /**
     * Buffers of their own for the smooth bow, so that every bow in view goes to the graphics card in one piece. Without them each bow is two
     * draws of its own, because its second texture ends the batch of its first. The light is registered after the bow it lies on.
     */
    @SubscribeEvent
    static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        String bow = "textures/entity/weapon/heartwood_of_pallas";
        for (RenderType type : List.of(RenderType.entityCutoutNoCull(texture(bow + ".png")), RenderType.eyes(texture(bow + "_glow.png")),
                RenderType.eyes(texture(bow + "_ready_glow.png")))) {
            event.registerRenderBuffer(type, new ByteBufferBuilder(type.bufferSize()));
        }
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, path);
    }

    @SubscribeEvent
    static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(RENDERED, CombatContent.VEIGOS_BLADE.get(), CombatContent.DARKEN_BLADE.get(),
                CombatContent.DARIUS_AXE.get(), CombatContent.SPEAR_OF_SHOJIN.get(),
                CombatContent.HEARTWOOD_OF_PALLAS.get());
    }
}
