package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** "Open my Hidden Seams", client to server. The server knows who asks and looks at their leggings itself. */
public record OpenSeamsPayload() implements CustomPacketPayload {

    public static final OpenSeamsPayload INSTANCE = new OpenSeamsPayload();

    public static final CustomPacketPayload.Type<OpenSeamsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "open_seams"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenSeamsPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
