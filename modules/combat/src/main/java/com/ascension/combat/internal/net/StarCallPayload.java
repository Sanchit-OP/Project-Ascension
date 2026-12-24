package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Starfall has called a star: who, where it lands, how wide it reaches and in how many ticks. One message a star; the client's own clock does the rest. */
public record StarCallPayload(int byId, Vec3 where, float radius, int ticks) implements CustomPacketPayload {

    public static final Type<StarCallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "star_call"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StarCallPayload> STREAM_CODEC = StreamCodec.of((buffer, star) -> {
        buffer.writeVarInt(star.byId);
        buffer.writeVec3(star.where);
        buffer.writeFloat(star.radius);
        buffer.writeVarInt(star.ticks);
    }, buffer -> new StarCallPayload(buffer.readVarInt(), buffer.readVec3(), buffer.readFloat(), ByteBufCodecs.VAR_INT.decode(buffer)));

    @Override
    public Type<StarCallPayload> type() {
        return TYPE;
    }
}
