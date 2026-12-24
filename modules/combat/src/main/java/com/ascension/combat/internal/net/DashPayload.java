package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Somebody dashes ({@link com.ascension.combat.internal.mechanics.Dash}). Their own client moves them; everybody's draws the trail behind them.
 *
 * @param playerId who
 * @param yaw      which way, in degrees
 * @param blocks   how far, if nothing is in the way
 * @param trail    what they leave behind them
 */
public record DashPayload(int playerId, float yaw, float blocks, Trail trail) implements CustomPacketPayload {

    /** What is left along the way: Galeforce's cut air, Rocketbelt's burning fuel, or nothing for the step a finisher takes. */
    public enum Trail {
        WIND, FIRE, NONE
    }

    public static final CustomPacketPayload.Type<DashPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "dash"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DashPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.playerId);
                buffer.writeFloat(payload.yaw);
                buffer.writeFloat(payload.blocks);
                buffer.writeEnum(payload.trail);
            },
            buffer -> new DashPayload(buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(), buffer.readEnum(Trail.class)));

    public void sendAround(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, this);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
