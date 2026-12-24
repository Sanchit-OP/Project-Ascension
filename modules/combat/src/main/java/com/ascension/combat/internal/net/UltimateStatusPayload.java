package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * How a player's own ultimate stands, server to client. Sent when something changes (a fight begins or ends, it is used, the rune path changes) and never
 * on a timer of a tick: between two of these the client counts on by itself.
 *
 * @param charge  ticks of fighting gathered
 * @param rest    ticks it still rests, or 0
 * @param filling whether the charge grows by one every tick from now on
 * @param path    the rune path that decides the move, as its place in the list, or -1 while the player has no ultimate
 */
public record UltimateStatusPayload(int charge, int rest, boolean filling, int path) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<UltimateStatusPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "ultimate_status"));

    public static final StreamCodec<ByteBuf, UltimateStatusPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UltimateStatusPayload::charge,
            ByteBufCodecs.VAR_INT, UltimateStatusPayload::rest,
            ByteBufCodecs.BOOL, UltimateStatusPayload::filling,
            ByteBufCodecs.VAR_INT, UltimateStatusPayload::path,
            UltimateStatusPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
