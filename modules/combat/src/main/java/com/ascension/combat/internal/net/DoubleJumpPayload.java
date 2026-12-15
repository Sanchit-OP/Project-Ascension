package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * "I just double-jumped" (the Cloudstep rune) &mdash; sent client to server, once, when the player presses jump in the air
 * with the rune on their page and nothing forbidding it. Empty: the server knows who sent it, and decides for itself whether it
 * counts. At most one per airtime, so never a per-tick packet (ADR-0007 rule 8).
 */
public record DoubleJumpPayload() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<DoubleJumpPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "double_jump"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DoubleJumpPayload> STREAM_CODEC = StreamCodec.unit(new DoubleJumpPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
