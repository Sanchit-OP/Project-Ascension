package com.ascension.combat.client.magic;

import com.ascension.combat.client.dev.Meter;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.net.ArcPayload;
import com.ascension.combat.internal.net.StarCallPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * What Aetherwright's keystones look like (docs/progression/power-rework.md section 5): {@link StarfallLook} and {@link ArcLook}. The server says once that
 * a star was called or a bolt thrown; everything after that runs on this client's own clock and is drawn as a few shapes, never as particles.
 *
 * <p>Ids, places and times only, every list with a ceiling, and all of it gone with the level (ADR-0007).
 */
public final class MagicLooks {

    static final double SEEN_FROM_SQR = 64.0 * 64.0;

    private static int clock;

    private MagicLooks() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((ClientTickEvent.Post event) -> tick());
        gameBus.addListener(MagicLooks::onRender);
        gameBus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clear());
        gameBus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) {
                clear();
            }
        });
    }

    private static void clear() {
        StarfallLook.clear();
        ArcLook.clear();
    }

    public static void receive(StarCallPayload star) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            StarfallLook.call(mc.level, star, clock, amount(star.byId()));
        }
    }

    public static void receive(ArcPayload arc) {
        if (Minecraft.getInstance().level != null) {
            ArcLook.receive(arc, clock, amount(arc.byId()));
        }
    }

    /** How strongly to draw what this one does: your own in full, somebody else's as the setting says. */
    private static float amount(int byId) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && byId == mc.player.getId() ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        clock++;
        StarfallLook.tick(clock);
        ArcLook.tick(mc.level, clock);
    }

    private static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || StarfallLook.isEmpty() && ArcLook.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float partial = Mth.clamp(event.getPartialTick().getGameTimeDeltaPartialTick(false), 0.0f, 1.0f);
        if (!StarfallLook.isEmpty()) {
            Meter.piece("starfall", buffers);
            StarfallLook.render(event.getPoseStack(), buffers, event.getCamera(), clock + partial);
        }
        if (!ArcLook.isEmpty()) {
            Meter.piece("arc", buffers);
            ArcLook.render(mc.level, event.getPoseStack(), buffers, event.getCamera(), partial, clock + partial);
        }
        buffers.endBatch();
        Meter.piece(null, buffers);
    }
}
