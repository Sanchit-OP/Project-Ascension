package com.ascension.combat.internal.ultimate;

import com.ascension.combat.internal.net.UltimateStatusPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A player's ultimate: how full it is and how long it still rests, which are kept through logout and death, and the one being used now, which is not.
 * Holds entity numbers, never entities (ADR-0007).
 */
public final class UltimateState {

    static final Codec<UltimateState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("charge", 0).forGetter(state -> state.charge),
            Codec.INT.optionalFieldOf("rest", 0).forGetter(state -> state.rest)).apply(instance, UltimateState::new));

    int charge;
    int rest;
    /** The game time until which the player counts as fighting a hostile mob. */
    long fightingUntil;
    Cast cast;
    /** What the player's own client was last told, and how many ticks ago. Not saved: whoever comes back is told again. */
    UltimateStatusPayload told = new UltimateStatusPayload(0, 0, false, -1);
    int toldAgo;
    /** The rune path that decides the move, looked up once a second, or -1. */
    int path = -1;

    public UltimateState() {
        this(0, 0);
    }

    private UltimateState(int charge, int rest) {
        this.charge = Math.clamp(charge, 0, UltimateRules.FULL);
        this.rest = Math.clamp(rest, 0, UltimateRules.REST);
    }

    /** One use, from the key press to its last blow. */
    static final class Cast {
        final UltimateMove move;
        /** The world it was begun in, and the only one it is anything in. */
        final ResourceKey<Level> level;
        int age;
        /** Where it happens: the place of the target, as long as there is one. */
        Vec3 centre;
        int target = -1;
        /** How far from that target it was laid, so that it goes along with it as it was aimed. */
        Vec3 beside = Vec3.ZERO;
        /** Who the Reaver goes to, in order; for Last Word, who stands on the mark. */
        final List<Integer> path = new ArrayList<>();
        /** Which way the Reaver goes through them: level, one long. */
        Vec3 way = Vec3.ZERO;
        /** How much of it each boss gets, decided at its first blow: {number, share}. */
        final List<float[]> shares = new ArrayList<>();

        Cast(UltimateMove move, ResourceKey<Level> level, Vec3 centre) {
            this.move = move;
            this.level = level;
            this.centre = centre;
        }
    }

    /** On a boss: when the last ultimate first hit it, and how many came close together before that. */
    static final class Crowd {
        long lastAt = Long.MIN_VALUE / 2;
        int before;

        /** Another one arrives. Returns how many came just before it. */
        int arrive(long now) {
            before = now - lastAt <= UltimateRules.CROWDED ? before + 1 : 0;
            lastAt = now;
            return before;
        }
    }
}
