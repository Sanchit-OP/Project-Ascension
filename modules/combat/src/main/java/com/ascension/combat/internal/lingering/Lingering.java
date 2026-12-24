package com.ascension.combat.internal.lingering;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.StatReader;
import com.ascension.combat.internal.mechanics.DamageKinds;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.mechanics.QuietDamage;
import com.ascension.combat.internal.net.LingeringBeatPayload;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import org.jetbrains.annotations.Nullable;

/**
 * Deals the beats of what lingers (docs/technical/lingering-damage.md). One ledger hangs on each server level and is looked at once a tick; it answers
 * at once when nothing is due, so a world where nobody burns pays for one comparison.
 */
public final class Lingering {

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AscensionCombat.MOD_ID);

    /** Never saved: what burned when the world closed has gone out. */
    private static final Supplier<AttachmentType<LingeringLedger>> LEDGER =
            TYPES.register("lingering", () -> AttachmentType.builder(LingeringLedger::new).build());

    /** Server thread only, set and cleared inside one call. */
    private static boolean beating;

    private Lingering() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        TYPES.register(modBus);
        modBus.addListener((DataPackRegistryEvent.NewRegistry event) ->
                event.dataPackRegistry(LingeringKind.REGISTRY, LingeringKind.CODEC, LingeringKind.CODEC));
        // Before the level's own tick, so that the lost health travels in the same tick as the word that a beat has landed.
        gameBus.addListener(Lingering::onLevelTick);
        gameBus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> forget(event.getEntity()));
        gameBus.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getEntity() instanceof LivingEntity living) {
                forget(living);
            }
        });
        // Armour still cuts a beat of the physical kinds, but six small beats a hit would wear it out six times as fast.
        gameBus.addListener((ArmorHurtEvent event) -> {
            if (beating) {
                event.setCanceled(true);
            }
        });
        LingeringCommands.register(gameBus);
    }

    public static boolean isBeat() {
        return beating;
    }

    /** @param times how many times the kind's own amount, or 0 to deal {@code amount} instead */
    public static boolean set(LivingEntity target, @Nullable LivingEntity by, ResourceKey<LingeringKind> key, float times, float amount) {
        if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || target.isInvulnerable()) {
            return false;
        }
        return kind(level, key).map(kind -> setHeld(level, target, by, kind, times, amount)).orElse(false);
    }

    static boolean setHeld(ServerLevel level, LivingEntity target, @Nullable LivingEntity by, Holder<LingeringKind> kind, float times, float amount) {
        float whole = times > 0.0f ? (float) (worth(kind.value(), target, by) * times) : amount;
        return level.getData(LEDGER).set(target.getUUID(), kind, by == null ? null : by.getUUID(), whole, level.getGameTime());
    }

    /** What one hit of this kind deals over its whole length, before the target's defence. */
    static double worth(LingeringKind kind, LivingEntity target, @Nullable LivingEntity by) {
        double health = target.getMaxHealth();
        double whole = kind.amount().of(health);
        if (by != null) {
            for (Map.Entry<CombatStat, LingeringKind.Share> grown : kind.perStat().entrySet()) {
                whole += Math.max(0.0, StatReader.value(by, grown.getKey())) * grown.getValue().of(health);
            }
        }
        return kind.atMost().isPresent() ? Math.min(whole, kind.atMost().get().of(health)) : whole;
    }

    public static float left(LivingEntity target, ResourceKey<LingeringKind> key) {
        return target.level() instanceof ServerLevel level
                ? kind(level, key).map(kind -> level.getData(LEDGER).left(target.getUUID(), kind)).orElse(0.0f) : 0.0f;
    }

    public static float ease(LivingEntity target, ResourceKey<LingeringKind> key, float share) {
        return target.level() instanceof ServerLevel level
                ? kind(level, key).map(kind -> level.getData(LEDGER).ease(target.getUUID(), kind, share)).orElse(0.0f) : 0.0f;
    }

    public static void end(LivingEntity target, ResourceKey<LingeringKind> key) {
        if (target.level() instanceof ServerLevel level) {
            kind(level, key).ifPresent(kind -> level.getData(LEDGER).end(target.getUUID(), kind));
        }
    }

    /** How many in this world carry something. For the checks. */
    static int carriers(ServerLevel level) {
        return level.getData(LEDGER).targets();
    }

    static Optional<Holder.Reference<LingeringKind>> kind(ServerLevel level, ResourceKey<LingeringKind> key) {
        return level.registryAccess().registryOrThrow(LingeringKind.REGISTRY).getHolder(key);
    }

    private static void forget(LivingEntity target) {
        if (target.level() instanceof ServerLevel level) {
            LingeringLedger ledger = level.getData(LEDGER);
            if (!ledger.isEmpty()) {
                ledger.forget(target.getUUID());
            }
        }
    }

    private static void onLevelTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        LingeringLedger ledger = level.getData(LEDGER);
        if (ledger.isEmpty()) {
            return;
        }
        for (LingeringLedger.Beat beat : ledger.due(level.getGameTime())) {
            if (level.getEntity(beat.target()) instanceof LivingEntity target && target.isAlive()) {
                deal(level, target, beat);
            } else {
                ledger.forget(beat.target());
            }
        }
    }

    static void deal(ServerLevel level, LivingEntity target, LingeringLedger.Beat beat) {
        LivingEntity by = entity(level, beat.by());
        // No direct entity: nothing struck, so nothing that asks what struck finds a weapon.
        DamageSource source = new DamageSource(beat.kind().value().damageType(), null, by);
        float before = target.getHealth() + target.getAbsorptionAmount();
        boolean outer = beating;
        beating = true;
        try {
            if (DamageKinds.isMagic(source)) {
                MagicDamage.applyBeat(target, source, beat.raw());
            } else {
                QuietDamage.hurt(target, source, beat.raw());
            }
        } finally {
            beating = outer;
        }
        float lost = before - target.getHealth() - target.getAbsorptionAmount();
        if (lost > 0.0f) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(target,
                    new LingeringBeatPayload(target.getId(), by == null ? -1 : by.getId(), beat.kind(), lost));
        }
    }

    private static @Nullable LivingEntity entity(ServerLevel level, @Nullable UUID id) {
        return id != null && level.getEntity(id) instanceof LivingEntity living ? living : null;
    }
}
