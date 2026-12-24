package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;

import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Arc, to everyone who can see its player: a bolt of so many strikes through these enemies in turn; or, with no enemies, that the weapon is charged now
 * ({@code strikes} above 0) or no longer (0).
 */
public record ArcPayload(int byId, int strikes, List<Integer> targets) implements CustomPacketPayload {

    public static final Type<ArcPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "arc"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ArcPayload::byId,
            ByteBufCodecs.VAR_INT, ArcPayload::strikes,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), ArcPayload::targets,
            ArcPayload::new);

    @Override
    public Type<ArcPayload> type() {
        return TYPE;
    }
}
