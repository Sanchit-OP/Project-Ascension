package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.api.stat.StatReader;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.net.StarCallPayload;
import com.ascension.combat.internal.rune.Reentry;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RuneHits;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.rune.Runes;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Aetherwright's Starfall keystone (docs/technical/rune-system.md section 4.3): a fully charged
 * hit, or any magic damage you deal, calls a star down on the target. It lands a moment later and
 * hurts everything near it, as magic. Every magic hit shortens the cooldown, so a magic build
 * rains stars.
 *
 * <p>The star is a place and a game tick on the player ({@link StarfallState}), landed by their
 * own next tick: no entity, no scheduler. The clients are told once, as it is called
 * ({@link StarCallPayload}), and draw the rest by themselves. Its own damage is magic, so {@link #LANDING} keeps it from calling another star in turn.
 *
 * <p>Its numbers are the rune's data: {@code base_damage}, {@code power_ratio} (a share of your Magic
 * Power), {@code radius}, {@code delay_seconds}, {@code cooldown_seconds},
 * {@code magic_hit_reduction_seconds} and {@code shorten_gap_seconds} (a magic hit shortens the cooldown at most this often).
 */
public final class StarfallEffects {

    public static final ResourceLocation ID = Runes.id("starfall");

    /** Guards a star's own damage from calling another star. */
    private static final Reentry LANDING = new Reentry();

    private StarfallEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(StarfallEffects::onIncomingDamage);
        bus.addListener(StarfallEffects::onPlayerTick);
        bus.addListener(StarfallEffects::onChangedWorld);
        MagicDamage.addObserver(StarfallEffects::onMagicDealt);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !(attacker.level() instanceof ServerLevel level)) {
            return;
        }

        Optional<RuneDefinition> rune = Runes.active(attacker, ID);
        if (rune.isPresent() && RuneHits.charged(event.getSource(), attacker, event.getEntity(), level.getGameTime())) {
            call(attacker, level, event.getEntity(), rune.get());
        }
    }

    private static void onMagicDealt(LivingEntity attacker, LivingEntity target, float amount) {
        if (LANDING.active() || com.ascension.combat.internal.lingering.Lingering.isBeat() || !(attacker instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        Optional<RuneDefinition> rune = Runes.active(player, ID);
        if (rune.isEmpty()) {
            return;
        }

        StarfallState state = player.getData(RuneAttachments.STARFALL.get());
        if (state.ready(level.getGameTime())) {
            call(player, level, target, rune.get());
        } else {
            state.shorten(rune.get().ticks("magic_hit_reduction_seconds", 1.0), level.getGameTime(),
                    rune.get().ticks("shorten_gap_seconds", 1.0));
        }
    }

    private static void call(ServerPlayer player, ServerLevel level, LivingEntity target, RuneDefinition values) {
        StarfallState state = player.getData(RuneAttachments.STARFALL.get());
        long now = level.getGameTime();
        if (state.ready(now)) {
            long delay = values.ticks("delay_seconds", 1.0);
            state.call(now, target.position(), delay, values.ticks("cooldown_seconds", 8.0));
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new StarCallPayload(player.getId(), target.position(), (float) values.value("radius", 3.0), (int) delay));
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.PLAYERS, 0.8f, 1.6f);
        }
    }

    /** A star that was still falling stays behind: its place means nothing in the other world, and it would strike whoever stands there. */
    private static void onChangedWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().getData(RuneAttachments.STARFALL.get()).land();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        StarfallState state = player.getData(RuneAttachments.STARFALL.get());
        if (!state.due(level.getGameTime())) {
            return;
        }
        Vec3 where = state.where();

        state.land();
        Optional<RuneDefinition> rune = Runes.active(player, ID);
        if (rune.isEmpty()) {
            return;
        }

        RuneDefinition values = rune.get();
        double radius = values.value("radius", 3.0);
        float damage = (float) (values.value("base_damage", 10.0)
                + values.value("power_ratio", 1.6) * StatReader.value(player, CombatStats.MAGIC_POWER));
        LANDING.run(() -> {
            for (LivingEntity foe : RuneTargets.foes(level, player, new AABB(where, where).inflate(radius, radius + 1.0, radius))) {
                MagicDamage.applyStrike(foe, level.damageSources().indirectMagic(player, player), damage);
            }
        });
        level.playSound(null, where.x, where.y, where.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5f, 1.8f);
    }
}
