package com.ascension.combat.client;

import com.ascension.combat.internal.net.AbilityCooldownSyncPayload;
import com.ascension.combat.internal.net.RunePageResultPayload;
import com.ascension.combat.internal.net.RunePageSyncPayload;
import com.ascension.combat.internal.net.StasisSyncPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side handlers for payloads sent to this player. Mirrors {@code ClientNetworkHandlers} in
 * {@code ascension-atmosphere}: one static method per payload type, doing the minimum client-side
 * work and nothing else.
 */
public final class ClientNetworkHandlers {

    private ClientNetworkHandlers() {
    }

    public static void onDash(com.ascension.combat.internal.net.DashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Dashes.begin(payload));
    }

    public static void onStasisSync(StasisSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            com.ascension.combat.client.spectacle.StasisView.sync(payload.active());
        });
    }

    public static void onRunePageSync(RunePageSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientRunePageCache.update(payload));
    }

    public static void onRunePageResult(RunePageResultPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof RuneScreen screen) {
                screen.onResult(payload.refusal());
            }
        });
    }

    public static void onRuneHudSync(com.ascension.combat.internal.net.RuneHudSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            long now = mc.level == null ? 0L : mc.level.getGameTime();
            com.ascension.combat.client.hud.ClientRuneHud.update(payload.entries(), now);
        });
    }

    public static void onMagicHit(com.ascension.combat.internal.net.MagicHitPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.hud.ClientMagicHit.pulse(payload.strength()));
    }

    public static void onUltimateStatus(com.ascension.combat.internal.net.UltimateStatusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.ultimate.ClientUltimate.accept(payload));
    }

    public static void onLingeringBeat(com.ascension.combat.internal.net.LingeringBeatPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.lingering.LingeringLook.receive(payload));
    }

    public static void onSpectacle(com.ascension.combat.internal.net.SpectaclePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.spectacle.SpectacleClient.receive(payload));
    }

    public static void onAbilityCooldownSync(AbilityCooldownSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientAbilityCooldowns.update(
                payload.key(), payload.endsAtGameTime(), payload.durationTicks()));
    }

    public static void onStarCall(com.ascension.combat.internal.net.StarCallPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.magic.MagicLooks.receive(payload));
    }

    public static void onArc(com.ascension.combat.internal.net.ArcPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.ascension.combat.client.magic.MagicLooks.receive(payload));
    }
}
