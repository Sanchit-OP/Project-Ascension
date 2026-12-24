package com.ascension.combat.internal.mechanics;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The sound and the burst of particles a legendary item makes when its active or big proc fires,
 * so using one is felt and seen by everyone nearby. Server side, sent to the clients in range by
 * vanilla's own packets: nothing new on the wire and nothing stored. Only vanilla's sounds and
 * particles, so there is no audio or art to ship.
 */
public final class Presence {

    private Presence() {
    }

    /** A sound at the player and {@code count} particles around their middle. A client player does nothing. */
    public static void burst(Player player, SoundEvent sound, float volume, float pitch,
                             ParticleOptions particle, int count, double spread) {
        burst(player, new Vec3(player.getX(), player.getY(0.5), player.getZ()), sound, volume, pitch, particle, count, spread);
    }

    /** The same for somebody who dashes off the way they face: the burst is left behind them, low, and not in front of their own eyes. */
    public static void burstBehind(Player player, SoundEvent sound, float volume, float pitch,
                                   ParticleOptions particle, int count, double spread) {
        Vec3 back = Vec3.directionFromRotation(0.0f, player.getYRot()).scale(-0.8);
        burst(player, new Vec3(player.getX() + back.x, player.getY(0.35), player.getZ() + back.z), sound, volume, pitch, particle, count, spread);
    }

    private static void burst(Player player, Vec3 at, SoundEvent sound, float volume, float pitch, ParticleOptions particle, int count, double spread) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
        level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.8, spread, 0.02);
    }
}
