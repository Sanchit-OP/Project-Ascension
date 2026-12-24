package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.lingering.LingeringKind;

import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A beat of damage over time has landed on somebody this player can see. This is all a client ever hears of it: not when it was set and not when it
 * was set again, so a fast weapon that sets it five times a second looks the same as one that sets it once.
 */
public record LingeringBeatPayload(int targetId, int byId, Holder<LingeringKind> kind, float amount) implements CustomPacketPayload {

    public static final Type<LingeringBeatPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "lingering_beat"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LingeringBeatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LingeringBeatPayload::targetId,
            ByteBufCodecs.VAR_INT, LingeringBeatPayload::byId,
            ByteBufCodecs.holderRegistry(LingeringKind.REGISTRY), LingeringBeatPayload::kind,
            ByteBufCodecs.FLOAT, LingeringBeatPayload::amount,
            LingeringBeatPayload::new);

    @Override
    public Type<LingeringBeatPayload> type() {
        return TYPE;
    }
}
