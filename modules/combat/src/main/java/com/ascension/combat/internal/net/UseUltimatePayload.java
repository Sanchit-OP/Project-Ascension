package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** "I pressed the ultimate key", client to server. Empty: the server knows who sent it and decides everything else. */
public record UseUltimatePayload() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<UseUltimatePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "use_ultimate"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UseUltimatePayload> STREAM_CODEC = StreamCodec.unit(new UseUltimatePayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
