package com.ascension.journal.internal;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Bosses being fought, and players dying: the two things a balance can be read from. Which mobs are bosses, tags say. */
final class FightWatch {

    /** Ours, by name only: this module does not know the one that fills it (ADR-0011). */
    private static final TagKey<EntityType<?>> OUR_BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("ascension_combat", "tier/boss"));
    private static final int MOST = 32;

    private final Keeper keeper;
    private final Map<UUID, Fight> fights = new HashMap<>();

    FightWatch(Keeper keeper) {
        this.keeper = keeper;
    }

    void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, this::onHurt);
        bus.addListener(EventPriority.LOWEST, this::onDeath);
    }

    void clear() {
        fights.clear();
    }

    private static String name(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    /** Whose doing it was, in a word: a player's name, a mob's kind, or the world's. */
    private static String doer(DamageSource source) {
        Entity doer = source.getEntity();
        return doer instanceof ServerPlayer player ? player.getScoreboardName() : doer != null ? name(doer.getType()) : source.getMsgId();
    }

    private void onHurt(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        if (!keeper.isOpen() || hurt.level().isClientSide() || !hurt.getType().is(Tags.EntityTypes.BOSSES) && !hurt.getType().is(OUR_BOSSES)) {
            return;
        }
        Fight fight = fights.get(hurt.getUUID());
        if (fight == null) {
            // A boss struck by its own kind or by a fall is not being fought yet.
            if (!(event.getSource().getEntity() instanceof ServerPlayer) || fights.size() >= MOST) {
                return;
            }
            fight = new Fight(name(hurt.getType()), hurt.level().dimension().location().toString(), Math.round(hurt.getX()), Math.round(hurt.getZ()),
                    hurt.getMaxHealth(), keeper.now());
            fights.put(hurt.getUUID(), fight);
        }
        fight.hit(doer(event.getSource()), event.getNewDamage(), hurt.getHealth(), keeper.now());
    }

    private void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!keeper.isOpen() || dead.level().isClientSide()) {
            return;
        }
        if (dead instanceof ServerPlayer player) {
            String world = player.level().dimension().location().toString();
            fights.values().forEach(each -> each.playerDied(world));
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("who", player.getScoreboardName());
            map.put("cause", event.getSource().getMsgId());
            Entity doer = event.getSource().getEntity();
            if (doer != null) {
                map.put("by", doer(event.getSource()));
            }
            map.put("world", world);
            map.put("x", player.getBlockX());
            map.put("y", player.getBlockY());
            map.put("z", player.getBlockZ());
            map.put("max_health", Math.round(player.getMaxHealth()));
            map.put("armor", Math.round(player.getAttributeValue(Attributes.ARMOR)));
            map.put("level", player.experienceLevel);
            keeper.tell("death", false, 0, () -> map);
            return;
        }
        Fight fight = fights.remove(dead.getUUID());
        if (fight != null) {
            keeper.tell("boss", true, 0, () -> fight.toMap(true));
        }
    }

    /** Once a second: fights nobody fights any more. */
    void look() {
        if (fights.isEmpty()) {
            return;
        }
        double now = keeper.now();
        for (Iterator<Fight> each = fights.values().iterator(); each.hasNext();) {
            Fight fight = each.next();
            if (fight.isOver(now)) {
                each.remove();
                keeper.tell("boss", false, 0, () -> fight.toMap(false));
            }
        }
    }
}
