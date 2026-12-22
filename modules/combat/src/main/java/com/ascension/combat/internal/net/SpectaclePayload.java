package com.ascension.combat.internal.net;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-to-client: one {@link SpectacleCue}, to everyone who can see it. Sent once for each moment, never on a timer. What each field means
 * depends on the cue and is written on it; entities travel as their network ids, so nothing here keeps one alive.
 *
 * @param subjectId the entity it happens to
 * @param otherId   the entity that caused it, or -1
 */
public record SpectaclePayload(SpectacleCue cue, int subjectId, int otherId, Vec3 position, Vec3 direction, float strength, int count)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SpectaclePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "spectacle"));

    private static final SpectacleCue[] CUES = SpectacleCue.values();

    public static final StreamCodec<RegistryFriendlyByteBuf, SpectaclePayload> STREAM_CODEC =
            StreamCodec.of(SpectaclePayload::write, SpectaclePayload::read);

    private static void write(RegistryFriendlyByteBuf buffer, SpectaclePayload payload) {
        buffer.writeVarInt(payload.cue.ordinal());
        buffer.writeVarInt(payload.subjectId);
        buffer.writeVarInt(payload.otherId);
        buffer.writeVec3(payload.position);
        buffer.writeFloat((float) payload.direction.x);
        buffer.writeFloat((float) payload.direction.y);
        buffer.writeFloat((float) payload.direction.z);
        buffer.writeFloat(payload.strength);
        buffer.writeVarInt(payload.count);
    }

    private static SpectaclePayload read(RegistryFriendlyByteBuf buffer) {
        return new SpectaclePayload(CUES[buffer.readVarInt()], buffer.readVarInt(), buffer.readVarInt(), buffer.readVec3(),
                new Vec3(buffer.readFloat(), buffer.readFloat(), buffer.readFloat()), buffer.readFloat(), buffer.readVarInt());
    }

    /** Sends this to every player who is tracking {@code near}, and to {@code near} if it is a player. */
    public void sendAround(Entity near) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(near, this);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
