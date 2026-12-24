package com.ascension.combat.client.weapon;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatContent;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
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
        event.registerReloadListener(WeaponModels.WORN);
    }

    @SubscribeEvent
    static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        WornRenderer.addToPlayers(event);
    }

    /**
     * Buffers of their own for the smooth weapons, so that all of a kind in view go to the graphics card in one piece. Without them each is two
     * draws of its own, because its second texture ends the batch of its first. The light is registered after the weapon it lies on.
     */
    @SubscribeEvent
    static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        for (Item weapon : drawnInTheHand()) {
            String path = "textures/entity/weapon/" + BuiltInRegistries.ITEM.getKey(weapon).getPath();
            keepBuffer(event, RenderType.entityCutoutNoCull(texture(path + ".png")));
            if (weapon != CombatContent.DARIUS_AXE.get()) {         // plain steel: nothing on it glows
                keepBuffer(event, AddedLight.of(texture(path + "_glow.png")));
            }
            if (weapon == CombatContent.HEARTWOOD_OF_PALLAS.get()) {
                keepBuffer(event, AddedLight.of(texture(path + "_ready_glow.png")));
            }
            if (weapon == CombatContent.DARKEN_BLADE.get()) {
                keepBuffer(event, AddedLight.of(texture(path + "_awake_glow.png")));
            }
        }
    }

    private static void keepBuffer(RegisterRenderBuffersEvent event, RenderType type) {
        event.registerRenderBuffer(type, new ByteBufferBuilder(type.bufferSize()));
    }

    /** The weapons made by tools/generate-smooth-weapons.py and tools/generate-darken-blade.py. Each can still show what it was, in a dev client. */
    public static List<Item> smooth() {
        return List.of(CombatContent.HEARTWOOD_OF_PALLAS.get(), CombatContent.GALEFORCE.get(), CombatContent.MORTAL_REMINDER.get(),
                CombatContent.DIVINE_SUNDERER.get(), CombatContent.RAGEFANG.get(), CombatContent.ENDLESS_HUNGER.get(), CombatContent.WRAITHBLADE.get(), CombatContent.DARKEN_BLADE.get(),
                CombatContent.VEIGOS_BLADE.get(), CombatContent.DARIUS_AXE.get(), CombatContent.SPEAR_OF_SHOJIN.get());
    }

    /** Everything {@link WeaponRenderer} draws: the weapons, and the hourglass, whose model comes from tools/generate-worn-models.py. */
    private static List<Item> drawnInTheHand() {
        return java.util.stream.Stream.concat(smooth().stream(), java.util.stream.Stream.of(CombatContent.ZONIAS_HOURGLASS.get())).toList();
    }

    /** The worn items whose 64x64 icons come from tools/generate-sharp-icons.py; they too can show what they were, in a dev client. */
    public static List<Item> sharpIcons() {
        return List.of(CombatContent.MERCURY_TREADS.get(), CombatContent.NINJA_TABI.get(), CombatContent.SWIFTY.get(), CombatContent.BERSERKERS_GREAVES.get(),
                CombatContent.WIZARDS_AGONY.get(), CombatContent.TASTED_BLOOD.get(), CombatContent.ZONIAS_HOURGLASS.get(),
                CombatContent.GUARDIAN_WING.get(), CombatContent.GARGOYLE_STONEPLATE.get(), CombatContent.ROCKETBELT.get(),
                CombatContent.COLLECTORS_PANTS.get(), CombatContent.UNENDING_DESPAIR.get(), CombatContent.PROTEAN_MASK.get(),
                CombatContent.EDGE_OF_NIGHT.get(), CombatContent.STERAKS_HARNESS.get());
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, path);
    }

    @SubscribeEvent
    static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(RENDERED, drawnInTheHand().toArray(Item[]::new));
        event.registerItem(WornArmour.NO_BOXES, WornArmour.items().toArray(Item[]::new));
    }
}
