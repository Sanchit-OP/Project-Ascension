package com.ascension.compat.immersivedamageindicators.internal;

import com.ascension.combat.api.lingering.LingeringBeatEvent;
import com.ascension.compat.immersivedamageindicators.internal.DamageIndicatorPositioning.Quiet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import toni.immersivedamageindicators.foundation.ParticleRegistry;
import toni.immersivedamageindicators.particle.DamageParticle;

/**
 * The numbers of damage over time ({@code ascension-combat}'s {@link LingeringBeatEvent}): the small, coloured ones.
 *
 * <p>Immersive Damage Indicators shows a number whenever something this player hit in the last two seconds loses health, so in the first two seconds it shows a
 * beat too, as if it were a hit, and after them it shows nothing. So: a number of its that belongs to a beat takes the beat's colour, and a beat it is silent
 * about gets one from here. A beat that falls into the same tick as a hit is part of that hit's number, which stays a hit's.
 */
public final class BeatNumbers {

    private static final float SIZE = 1.0f;

    /** A beat of the last two ticks that has no number yet. An id and a place, nothing of the level (ADR-0007). */
    private static final class Beat {
        private final int target;
        private final Vec3 at;
        private final int color;
        private final float amount;
        private int age;

        private Beat(int target, Vec3 at, int color, float amount) {
            this.target = target;
            this.at = at;
            this.color = color;
            this.amount = amount;
        }
    }

    private static final List<Beat> WAITING = new ArrayList<>();
    private static Beat showing;

    private BeatNumbers() {
    }

    public static void register() {
        DamageIndicatorPositioning.quiet = BeatNumbers::claim;
        NeoForge.EVENT_BUS.addListener(BeatNumbers::onBeat);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
    }

    private static void onBeat(LingeringBeatEvent event) {
        if (event.mine() && event.amount() > 0.0f) {
            WAITING.add(new Beat(event.target().getId(), event.target().position(), event.kind().color(), event.amount()));
        }
    }

    /** Whose number is this? A beat's own from {@link #tick}, or one that Immersive Damage Indicators has just made for a target with a beat. */
    private static Quiet claim(DamageParticle particle) {
        if (showing != null) {
            return new Quiet(showing.color, SIZE);
        }
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < WAITING.size(); i++) {
            Beat beat = WAITING.get(i);
            if (mc.level != null && mc.level.getEntity(beat.target) instanceof LivingEntity target && target.position().distanceToSqr(particle.getPos()) < 0.01) {
                WAITING.remove(i);
                return justHit(target) ? null : new Quiet(beat.color, SIZE);
            }
        }
        return null;
    }

    private static boolean justHit(LivingEntity target) {
        return target.hurtTime > 0 && target.hurtTime >= target.hurtDuration - 1;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            WAITING.clear();
            return;
        }
        for (int i = WAITING.size() - 1; i >= 0; i--) {
            Beat beat = WAITING.get(i);
            if (++beat.age < 2) {
                continue; // its loss of health may arrive a tick after the news of it
            }
            WAITING.remove(i);
            Entity target = mc.level.getEntity(beat.target);
            Vec3 at = target == null ? beat.at : target.position();
            showing = beat;
            mc.level.addParticle(ParticleRegistry.DAMAGE_PARTICLE, at.x, at.y, at.z, beat.amount, 0.0, 0.0);
            showing = null;
        }
    }
}
