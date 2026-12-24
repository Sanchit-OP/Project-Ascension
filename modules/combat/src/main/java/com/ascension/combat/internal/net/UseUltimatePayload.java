package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * "Use my ultimate", client to server: at once, and the server finds the best place, or where the player held the key and aimed. The server knows who sent it,
 * looks at the place itself and decides everything else.
 *
 * @param target the foe under the mark, or -1
 * @param spot   where the mark lay, or nothing for a short tap
 */
public record UseUltimatePayload(int target, Optional<Vec3> spot) implements CustomPacketPayload {

    public static final UseUltimatePayload AT_ONCE = new UseUltimatePayload(-1, Optional.empty());

    public static final CustomPacketPayload.Type<UseUltimatePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "use_ultimate"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UseUltimatePayload> STREAM_CODEC = StreamCodec.of(UseUltimatePayload::write, UseUltimatePayload::read);

    private static void write(RegistryFriendlyByteBuf out, UseUltimatePayload payload) {
        out.writeVarInt(payload.target + 1);
        out.writeOptional(payload.spot, (buffer, at) -> buffer.writeVec3(at));
    }

    private static UseUltimatePayload read(RegistryFriendlyByteBuf in) {
        int target = in.readVarInt() - 1;
        return new UseUltimatePayload(target, in.readOptional(buffer -> buffer.readVec3()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
