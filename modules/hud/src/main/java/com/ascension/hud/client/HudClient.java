package com.ascension.hud.client;

import com.ascension.core.api.client.HudRegistry;
import com.ascension.hud.AscensionHud;
import com.ascension.hud.internal.HudConfig;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Client-side wiring. Annotated {@link Dist#CLIENT}, so FML never loads this class or anything it
 * references on a dedicated server; keeping every client entry point here makes that checkable by
 * eye.
 */
@EventBusSubscriber(modid = AscensionHud.MOD_ID, value = Dist.CLIENT)
public final class HudClient {

    private static final ResourceLocation HOST_ID =
            ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "hud");

    /** The health row's id, which the config can hide. */
    static final ResourceLocation VITALS_ID =
            ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "vitals");

    /** The mount's id, which the config can hide. */
    static final ResourceLocation MOUNT_ID =
            ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "mount");

    /** Where vanilla ends the chat, up from the foot of the screen. */
    private static final int CHAT_FOOT = 40;

    /** Holds only health numbers; never a player (ADR-0007). */
    private static final VitalsElement VITALS = new VitalsElement();

    private static long vanillaStarted;

    private HudClient() {
    }

    /** Tell other modules a host is here, and add the elements this mod draws itself. */
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HudRegistry.declareHost(HOST_ID);
        HudRegistry.register(VITALS_ID, VITALS);
        HudRegistry.register(MOUNT_ID, new MountElement());
        // Dormant unless its trigger file is in the game directory.
        com.ascension.hud.client.dev.HudScreenshots.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(HOST_ID, new HudLayer());
    }

    /**
     * Take vanilla's hearts, armour, food and experience off the screen while ours are drawn.
     *
     * <p>Armour goes with them: vanilla's icons show vanilla armour points, which no longer matter
     * (the Armor stat does, and it has its own block). Only while the master switch is on, so a pack
     * that wants vanilla's HUD back gets all of it.
     */
    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (!HudConfig.INSTANCE.enabled.getAsBoolean() || HudLayer.vitalsHidden) {
            return;
        }
        ResourceLocation name = event.getName();
        if (VanillaGuiLayers.PLAYER_HEALTH.equals(name)
                || VanillaGuiLayers.ARMOR_LEVEL.equals(name)
                || VanillaGuiLayers.FOOD_LEVEL.equals(name)
                || VanillaGuiLayers.EXPERIENCE_BAR.equals(name)
                || VanillaGuiLayers.EXPERIENCE_LEVEL.equals(name)) {
            event.setCanceled(true);
        }
    }

    /**
     * The hotbar, the item's name, the status effects and the animal one rides in our own look, each in vanilla's place in the order of things. Last
     * of all listeners, so that whoever hides one of them hides ours with it.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVanillaLayer(RenderGuiLayerEvent.Pre event) {
        ResourceLocation name = event.getName();
        if (VanillaGuiLayers.HOTBAR.equals(name) && HudConfig.INSTANCE.enabled.getAsBoolean()) {
            // What vanilla and other mods stack over the hotbar after this, its messages and the like, goes over ours too.
            Gui gui = Minecraft.getInstance().gui;
            gui.leftHeight = Math.max(gui.leftHeight, HudLayer.reach);
            gui.rightHeight = Math.max(gui.rightHeight, HudLayer.reach);
        }
        if (VanillaGuiLayers.HOTBAR.equals(name)) {
            long started = HudFrameCost.begin();
            if (SmoothHud.hotbar(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false))) {
                event.setCanceled(true);
                HudFrameCost.end(started);
                return;
            }
        } else if ((VanillaGuiLayers.SELECTED_ITEM_NAME.equals(name) || VanillaGuiLayers.EFFECTS.equals(name)) && SmoothHud.sheet() != null) {
            event.setCanceled(true);
            return;
        } else if ((VanillaGuiLayers.VEHICLE_HEALTH.equals(name) || VanillaGuiLayers.JUMP_METER.equals(name)) && !HudLayer.mountHidden
                && SmoothHud.sheet() != null) {
            event.setCanceled(true);
            return;
        }
        vanillaStarted = timed(name) ? HudFrameCost.begin() : 0L;
    }

    @SubscribeEvent
    public static void afterVanillaLayer(RenderGuiLayerEvent.Post event) {
        if (timed(event.getName())) {
            HudFrameCost.end(vanillaStarted);
        }
    }

    private static boolean timed(ResourceLocation name) {
        return VanillaGuiLayers.HOTBAR.equals(name) || VanillaGuiLayers.SELECTED_ITEM_NAME.equals(name) || VanillaGuiLayers.EFFECTS.equals(name)
                || VanillaGuiLayers.BOSS_OVERLAY.equals(name);
    }

    /** A boss's bar that no other mod has drawn by itself. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (SmoothHud.sheet() != null && SmoothHud.BOSSES.add(event.getBossEvent(), event.getY())) {
            event.setCanceled(true);
            event.setIncrement(BossBars.STEP);
        }
    }

    /**
     * The chat's lines, lifted off the health row and what is stacked on it. An opened chat stays where it is: a click on a word in it is looked for there.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChat(CustomizeGuiOverlayEvent.Chat event) {
        int lift = HudLayer.underChat - CHAT_FOOT;
        if (lift <= 0 || !HudConfig.INSTANCE.enabled.getAsBoolean()) {
            return;
        }
        // NeoForge divides the way by the chat's scale once too often, so it is multiplied here.
        int up = (int) Math.ceil(lift * Minecraft.getInstance().gui.getChat().getScale());
        event.setPosY(Math.min(event.getPosY(), event.getGuiGraphics().guiHeight() - CHAT_FOOT - up));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !Minecraft.getInstance().isPaused()) {
            SmoothHud.tick(player);
        }
    }

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "hud_sheet"),
                    DefaultVertexFormat.POSITION_TEX_COLOR), HudPen::shader);
        } catch (IOException e) {
            LogUtils.getLogger().error("The HUD's shader cannot be read; it is drawn plainly.", e);
        }
    }

    @SubscribeEvent
    public static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> SmoothHud.reload());
    }

    /** For a dev client's pictures: {@code forged}, {@code clean}, or {@code plain} as it is when the pictures cannot be read. */
    public static void tryOn(String look) {
        SmoothHud.tryOn(look);
    }

    /** Drop the remembered red part of the health bar, the last item and the effects when leaving a world. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        VITALS.reset();
        SmoothHud.reset();
    }
}
