package com.ascension.combat.internal.mechanics;

import com.ascension.combat.AscensionCombat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A change to somebody's attribute that ends by itself: Heavy Sky's slowness, the Magic Resist Unweave takes, Momentum's speed. Setting it again moves
 * its end and its amount. One small ledger of ids and times on each server level (ADR-0007), looked at only when the soonest of them is due; the
 * modifiers are not saved, so whoever is unloaded comes back without them.
 */
public final class TimedModifiers {

    /** One rune may change two attributes under one id, so the attribute is part of it. */
    private record Key(UUID target, Holder<Attribute> attribute, ResourceLocation id) {
    }

    private static final class Ledger {
        private final Map<Key, Long> running = new HashMap<>();
        private long soonest = Long.MAX_VALUE;
    }

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AscensionCombat.MOD_ID);
    private static final Supplier<AttachmentType<Ledger>> LEDGER =
            TYPES.register("timed_modifiers", () -> AttachmentType.builder(Ledger::new).build());

    private TimedModifiers() {
    }

    public static void register(IEventBus modBus, IEventBus gameBus) {
        TYPES.register(modBus);
        gameBus.addListener(TimedModifiers::onLevelTick);
    }

    /** Puts a modifier on for {@code ticks}, in place of the one with this id. Does nothing for a target without the attribute. */
    public static void set(LivingEntity target, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation,
            long ticks) {
        AttributeInstance instance = target.getAttribute(attribute);
        if (instance == null || !(target.level() instanceof ServerLevel level) || ticks <= 0) {
            return;
        }
        AttributeModifier there = instance.getModifier(id);
        if (there == null || there.amount() != amount || there.operation() != operation) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
        long until = level.getGameTime() + ticks;
        Ledger ledger = level.getData(LEDGER);
        ledger.running.put(new Key(target.getUUID(), attribute, id), until);
        ledger.soonest = Math.min(ledger.soonest, until);
    }

    /** What this modifier gives the target now, 0 without it. */
    public static double amount(LivingEntity target, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = target.getAttribute(attribute);
        AttributeModifier there = instance == null ? null : instance.getModifier(id);
        return there == null ? 0.0 : there.amount();
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Ledger ledger = level.getData(LEDGER);
        long now = level.getGameTime();
        if (now < ledger.soonest) {
            return;
        }
        ledger.soonest = Long.MAX_VALUE;
        for (Iterator<Map.Entry<Key, Long>> all = ledger.running.entrySet().iterator(); all.hasNext();) {
            Map.Entry<Key, Long> one = all.next();
            if (now < one.getValue()) {
                ledger.soonest = Math.min(ledger.soonest, one.getValue());
                continue;
            }
            all.remove();
            LivingEntity target = find(level, one.getKey().target());
            AttributeInstance instance = target == null ? null : target.getAttribute(one.getKey().attribute());
            if (instance != null) {
                instance.removeModifier(one.getKey().id());
            }
        }
    }

    /** A player keeps their modifiers through a change of world, so they are looked for everywhere; anybody else is a new entity there. */
    private static LivingEntity find(ServerLevel level, UUID id) {
        return level.getEntity(id) instanceof LivingEntity living ? living : level.getServer().getPlayerList().getPlayer(id);
    }
}
