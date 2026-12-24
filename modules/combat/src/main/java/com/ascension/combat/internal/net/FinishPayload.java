package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** "I sneaked and used my hand on this mob to finish it", client to server. The server checks all of it again. */
public record FinishPayload(int mobId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FinishPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "finish"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FinishPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, FinishPayload::mobId, FinishPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
