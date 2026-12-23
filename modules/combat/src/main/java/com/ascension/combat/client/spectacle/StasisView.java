package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.CombatKeybinds;
import com.ascension.combat.internal.CombatClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.Input;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Stasis as the one it happens to sees it. Gold closes in from the edges of their view; then they leave their own eyes and see themselves standing there,
 * and are drawn back in as it ends. Somebody who already played in third person keeps their camera where it was.
 *
 * <p>Also holds the movement keys, because a statue does not jump.
 */
public final class StasisView {

    /** Still inside the head while the gold closes in. */
    private static final float INSIDE_TICKS = 3.0f;
    private static final float LEAVE_TICKS = 10.0f;
    private static final float RETURN_TICKS = 6.0f;
    private static final float EDGE_FADE_TICKS = 9.0f;

    private static boolean active;
    private static boolean outside;
    private static int heldSlot;
    private static CameraType before;
    private static float startedAt;
    /** When it will end if nothing cuts it short, so that the way back in can start before that; or -1 if nobody said. */
    private static float endsAt = -1.0f;
    private static float releasedAt = -100.0f;

    private StasisView() {
    }

    /** The server says it began or ended for this player. */
    public static void sync(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        float now = SpectacleClient.now(0.0f);
        if (on) {
            if (!active) {
                before = mc.options.getCameraType();
            }
            active = true;
            com.ascension.combat.client.Dashes.stop();
            startedAt = now;
            heldSlot = mc.player == null ? 0 : mc.player.getInventory().selected;
            outside = !before.isFirstPerson() || HeartwoodDraw.classic() || still();
            if (outside && before.isFirstPerson()) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (active) {
            mc.options.setCameraType(before);
            active = false;
            KeyMapping.setAll();                  // whoever kept a key down all the while gets it back
            endsAt = -1.0f;
            releasedAt = now;
        }
    }

    static void lasts(float until) {
        endsAt = until;
    }

    /** The player asked for a camera that nothing moves: then it changes places at once, as it used to. */
    private static boolean still() {
        return CombatClientConfig.INSTANCE.cameraMotion.get() <= 0.0;
    }

    static void clear() {
        if (active) {
            sync(false);
        }
        releasedAt = -100.0f;
    }

    static void tick(float now) {
        if (active && !outside && now >= startedAt + INSIDE_TICKS) {
            outside = true;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    static void cameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (!active || !before.isFirstPerson() || HeartwoodDraw.classic() || still()) {
            return;
        }
        float now = SpectacleClient.now(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        float out = SpectacleMath.easeOut(SpectacleMath.clamp((now - startedAt - INSIDE_TICKS) / LEAVE_TICKS));
        float back = endsAt < 0.0f ? 1.0f : SpectacleMath.clamp((endsAt - now) / RETURN_TICKS);
        back = back * back * (3.0f - 2.0f * back);
        event.setDistance(event.getDistance() * (0.22f + 0.78f * Math.min(out, back)));
    }

    /** The server refuses everything a player in stasis tries. Here the keys are let go before anything reads them, so no swing or half-eaten apple shows first. */
    static void letGo(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null) {
            return;
        }
        Options options = mc.options;
        release(options.keyAttack, options.keyUse, options.keyDrop, options.keySwapOffhand, options.keyPickItem, options.keyInventory);
        release(options.keyHotbarSlots);
        release(CombatKeybinds.abilityKeys());
        mc.player.getInventory().selected = heldSlot;
        if (mc.screen instanceof AbstractContainerScreen<?>) {
            mc.player.closeContainer();
        }
    }

    private static void release(KeyMapping... keys) {
        for (KeyMapping key : keys) {
            key.setDown(false);
            while (key.consumeClick()) {
                // thrown away
            }
        }
    }

    static void holdKeys(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        event.getEntity().setDeltaMovement(Vec3.ZERO); // a mob leaning on a statue does not push it along
        Input input = event.getInput();
        input.forwardImpulse = 0.0f;
        input.leftImpulse = 0.0f;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    static void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "stasis"),
                (LayeredDraw.Layer) StasisView::drawEdge);
    }

    private static void drawEdge(GuiGraphics graphics, DeltaTracker timer) {
        float now = SpectacleClient.now(timer.getGameTimeDeltaPartialTick(false));
        float since = now - releasedAt;
        if (!active && since >= EDGE_FADE_TICKS || HeartwoodDraw.classic() || Minecraft.getInstance().options.hideGui) {
            return;
        }
        float edge;
        float wash;
        if (active) {
            float age = now - startedAt;
            float closing = SpectacleMath.clamp(age / 2.5f);
            float settled = SpectacleMath.clamp((age - INSIDE_TICKS) / LEAVE_TICKS);
            edge = closing * (1.0f - 0.5f * settled);
            wash = before.isFirstPerson() ? 0.5f * closing * (1.0f - SpectacleMath.clamp((age - INSIDE_TICKS) / 6.0f)) : 0.0f;
        } else {
            float left = 1.0f - since / EDGE_FADE_TICKS;
            edge = 0.7f * left;
            wash = 0.3f * left * left;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (wash > 0.01f) {
            graphics.fill(0, 0, width, height, FastColor.ARGB32.color(Math.round(wash * 255.0f), 255, 214, 110));
        }
        RenderSystem.enableBlend();
        graphics.setColor(1.0f, 1.0f, 1.0f, edge);
        graphics.blit(Radiance.EDGE, 0, 0, width, height, 0.0f, 0.0f, 320, 180, 320, 180);
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
    }
}
