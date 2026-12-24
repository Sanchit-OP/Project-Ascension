package com.ascension.combat.internal.mechanics;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The sound and the burst of particles a legendary item makes when its active or big proc fires,
 * so using one is felt and seen by everyone nearby. Server side, sent to the clients in range by
 * vanilla's own packets: nothing new on the wire and nothing stored.
 */
public final class Presence {

    private Presence() {
    }

    /** A sound at the player and {@code count} particles around their middle. A client player does nothing. */
    public static void burst(Player player, SoundEvent sound, float volume, float pitch,
                             ParticleOptions particle, int count, double spread) {
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
        }
        burst(player, particle, count, spread);
    }

    /** Only the particles. */
    public static void burst(Player player, ParticleOptions particle, int count, double spread) {
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(particle, player.getX(), player.getY(0.5), player.getZ(), count, spread, spread * 0.8, spread, 0.02);
        }
    }

    /** A sound for this player's ears only, at their own ear: nobody else has a use for it. */
    public static void whisper(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.playNotifySound(sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** For somebody who dashes off the way they face: the burst is left behind them, low, and not in front of their own eyes, and the sound goes with them. */
    public static void dash(Player player, SoundEvent sound, ParticleOptions particle, int count, double spread) {
        if (player.level() instanceof ServerLevel level) {
            Vec3 back = Vec3.directionFromRotation(0.0f, player.getYRot()).scale(-0.8);
            carried(player, sound);
            level.sendParticles(particle, player.getX() + back.x, player.getY(0.35), player.getZ() + back.z, count, spread, spread * 0.8, spread, 0.02);
        }
    }

    /** A sound of our own that stays on the player while it plays: nobody runs out of their own turbine. */
    public static void carried(Player player, SoundEvent sound) {
        player.level().playSound(null, player, sound, SoundSource.PLAYERS, 0.6f, 0.97f + 0.06f * player.getRandom().nextFloat());
    }
}
