package com.ascension.combat.internal.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.growth.GrowthProgress;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.mechanics.Movements;
import com.ascension.combat.internal.mechanics.TeamFire;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.core.api.TeamRegistry;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Ultimates, on the server: how they charge, when one may be used, and what each does (docs/progression/combat-spectacle.md section 4, approved by Sanchit
 * 2026-12-22). A player's rune path decides the move. Nothing is drawn yet, so {@link UltimateConfig} keeps them off.
 *
 * <p>Foes are looked for when a blow falls, in a box, never on every tick (ADR-0007).
 */
public final class Ultimates {

    /** Who counts as a boss: eight hundredths of its health, instead of a multiple of the attacker's own damage. */
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "tier/boss"));

    private static final double SIGHT = 24.0;
    private static final double REAVER_REACH = 8.0;
    private static final int REAVER_CUTS = 5;
    private static final int LIGHTS = 8;
    private static final double RING = 5.0;

    private Ultimates() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Ultimates::onPlayerTick);
        bus.addListener(EventPriority.LOW, Ultimates::onIncomingDamage);
        bus.addListener(Ultimates::onChangeTarget);
        bus.addListener(Ultimates::onClone);
        bus.addListener(Ultimates::onLoggedOut);
    }

    private static UltimateState state(ServerPlayer player) {
        return player.getData(UltimateContent.STATE.get());
    }

    // --- charging ---

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !UltimateConfig.ENABLED.get()) {
            return;
        }
        UltimateState state = state(player);
        if (state.rest > 0) {
            state.rest--;
        } else if (state.charge < UltimateRules.FULL && player.level().getGameTime() < state.fightingUntil) {
            state.charge = UltimateRules.filled(state.charge, state.rest, true);
        }
        if (state.cast != null) {
            advance(player, state);
        }
    }

    /** A blow between the player and a hostile mob, either way, is a fight; falling down a hole is not. Bulwark's ring halves what its friends take. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0.0f || !UltimateConfig.ENABLED.get()) {
            return;
        }
        LivingEntity hurt = event.getEntity();
        Entity by = event.getSource().getEntity();
        if (hurt instanceof ServerPlayer player && by instanceof Enemy) {
            fighting(player);
        } else if (by instanceof ServerPlayer player && RuneTargets.wasFoe(player, hurt)) {
            fighting(player);
        }
        if (hurt instanceof ServerPlayer player && isHeld(player)) {
            event.setAmount(event.getAmount() * 0.5f);
        }
    }

    private static void fighting(ServerPlayer player) {
        state(player).fightingUntil = player.level().getGameTime() + UltimateRules.FIGHT_WINDOW;
    }

    private static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player) {
            UltimateState state = state(player);
            state.charge = UltimateRules.afterDeath(state.charge);
            state.cast = null;
        }
    }

    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getExistingData(UltimateContent.STATE.get()).ifPresent(state -> state.cast = null);
        }
    }

    // --- the key ---

    /** The key was pressed. The server decides whether anything happens, and says why not. */
    public static void tryUse(ServerPlayer player) {
        if (!UltimateConfig.ENABLED.get() || !player.isAlive() || player.isSpectator() || com.ascension.combat.internal.mechanics.Stasis.holds(player)) {
            return;
        }
        String refusal = refusal(player);
        if (refusal != null) {
            player.displayClientMessage(Component.translatable("message.ascension_combat.ultimate." + refusal), true);
            return;
        }
        UltimateMove move = UltimateMove.of(player.getData(CombatAttachments.RUNE_PAGE).page().primary().orElseThrow());
        if (begin(player, move)) {
            UltimateState state = state(player);
            state.charge = 0;
            state.rest = UltimateRules.REST;
        } else {
            player.displayClientMessage(Component.translatable("message.ascension_combat.ultimate.no_target"), true);
        }
    }

    /** Why this player cannot use one now, as the end of a message's name, or null if they can. */
    static String refusal(ServerPlayer player) {
        UltimateState state = state(player);
        if (RuneConfig.INSTANCE.unlocks.get() == RuneConfig.Unlocks.PROGRESSIVE && GrowthProgress.milestonesReached(player) < UltimateRules.MILESTONE) {
            return "locked";
        }
        if (player.getData(CombatAttachments.RUNE_PAGE).page().primary().isEmpty()) {
            return "no_path";
        }
        if (state.cast != null || inStasis(player)) {
            return "busy";
        }
        if (state.rest > 0) {
            return "resting";
        }
        if (state.charge < UltimateRules.FULL) {
            return "charging";
        }
        return player.getMainHandItem().isEmpty() ? "no_weapon" : null;
    }

    private static boolean inStasis(ServerPlayer player) {
        long now = player.level().getGameTime();
        return player.getData(CombatAttachments.ZONIAS_HOURGLASS_STASIS).isActive(now) || player.getData(CombatAttachments.GUARDIAN_WING_STASIS).isActive(now);
    }

    /** Starts a move, or returns false when it would hit nobody, so that five minutes are never spent on air. */
    static boolean begin(ServerPlayer player, UltimateMove move) {
        UltimateState.Cast cast = new UltimateState.Cast(move, player.position());
        switch (move) {
            case LAST_WORD, FALLING_SKY -> {
                Optional<LivingEntity> target = aimedAt(player);
                if (target.isEmpty()) {
                    return false;
                }
                cast.target = target.get().getId();
                cast.centre = target.get().position();
            }
            case NOBODY_SAW -> {
                foes(player, player.position(), REAVER_REACH).stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(REAVER_CUTS)
                        .forEach(foe -> cast.path.add(foe.getId()));
                if (cast.path.isEmpty()) {
                    return false;
                }
                for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SIGHT), mob -> mob.getTarget() == player)) {
                    mob.setTarget(null);
                }
            }
            case HOLD_HERE -> {
            }
        }
        state(player).cast = cast;
        return true;
    }

    /** What the player looks at, or else the foe nearest to them. */
    private static Optional<LivingEntity> aimedAt(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = player.getLookAngle().scale(SIGHT);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach), player.getBoundingBox().expandTowards(reach).inflate(1.0),
                entity -> entity instanceof LivingEntity living && mayHit(player, living) && player.hasLineOfSight(living), SIGHT * SIGHT);
        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return Optional.of(living);
        }
        return foes(player, player.position(), SIGHT / 2).stream().filter(player::hasLineOfSight).min(Comparator.comparingDouble(player::distanceToSqr));
    }

    // --- while it plays ---

    private static void advance(ServerPlayer player, UltimateState state) {
        UltimateState.Cast cast = state.cast;
        if (!player.isAlive()) {
            state.cast = null;
            return;
        }
        cast.age++;
        if (cast.target >= 0 && player.level().getEntity(cast.target) instanceof LivingEntity target && target.isAlive()) {
            cast.centre = target.position();
        }
        switch (cast.move) {
            case LAST_WORD -> {
                if (cast.age == 30) {
                    strikeAll(player, cast, 3.5, 1.0f);
                }
            }
            case NOBODY_SAW -> {
                if (cast.age % 8 == 0 && cast.age / 8 <= cast.path.size()
                        && player.level().getEntity(cast.path.get(cast.age / 8 - 1)) instanceof LivingEntity foe && mayHit(player, foe)) {
                    cast.centre = foe.position();
                    cast.target = foe.getId();
                    strike(player, cast, foe, 1.0f);
                }
                if (cast.age == cast.move.length - 2) {
                    stepOutBehind(player, cast);
                }
            }
            case FALLING_SKY -> {
                if (cast.age >= 18 && (cast.age - 18) % 4 == 0 && (cast.age - 18) / 4 < LIGHTS) {
                    strikeAll(player, cast, 4.0, 1.0f / LIGHTS);
                }
            }
            case HOLD_HERE -> {
                if (cast.age == cast.move.length) {
                    strikeAll(player, cast, RING + 1.0, 1.0f);
                }
            }
        }
        if (cast.age >= cast.move.length) {
            state.cast = null;
        }
    }

    /** Behind the last one cut, facing its back, if there is room to stand; otherwise the player stays where they are. */
    private static void stepOutBehind(ServerPlayer player, UltimateState.Cast cast) {
        if (!(player.level().getEntity(cast.target) instanceof LivingEntity last)) {
            return;
        }
        float back = last.getYRot() * (float) (Math.PI / 180.0);
        double away = last.getBbWidth() / 2 + player.getBbWidth() / 2 + 0.6;
        Vec3 spot = last.position().add(Math.sin(back) * away, 0.1, -Math.cos(back) * away);
        if (player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(spot))) {
            player.teleportTo(player.serverLevel(), spot.x, spot.y, spot.z, last.getYRot(), player.getXRot());
            Movements.moved(player);
        }
    }

    private static void strikeAll(ServerPlayer player, UltimateState.Cast cast, double radius, float part) {
        for (LivingEntity foe : foes(player, cast.centre, radius)) {
            strike(player, cast, foe, part);
        }
    }

    /** One blow. {@code part} is how much of the whole ultimate it is. */
    private static void strike(ServerPlayer player, UltimateState.Cast cast, LivingEntity foe, float part) {
        boolean boss = foe.getType().is(BOSSES);
        float damage = part * UltimateRules.damage(boss, foe.getMaxHealth(), player.getAttributeValue(Attributes.ATTACK_DAMAGE), cast.move.strength);
        if (boss) {
            damage *= share(cast, foe);
        } else if (foe instanceof Player) {
            damage = UltimateRules.againstPlayer(damage, foe.getMaxHealth(), part);
        }
        MagicDamage.applyStrike(foe, player.damageSources().indirectMagic(player, player), damage);
    }

    private static float share(UltimateState.Cast cast, LivingEntity boss) {
        for (float[] known : cast.shares) {
            if (known[0] == boss.getId()) {
                return known[1];
            }
        }
        float share = UltimateRules.share(boss.getData(UltimateContent.CROWD.get()).arrive(boss.level().getGameTime()));
        cast.shares.add(new float[] {boss.getId(), share});
        return share;
    }

    // --- who ---

    private static List<LivingEntity> foes(ServerPlayer player, Vec3 centre, double radius) {
        ServerLevel level = player.serverLevel();
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, radius * 2, radius * 2 + 2, radius * 2),
                foe -> mayHit(player, foe) && distanceToBox(foe.getBoundingBox(), centre) <= radius);
    }

    private static double distanceToBox(AABB box, Vec3 from) {
        return Math.sqrt(box.distanceToSqr(from));
    }

    /** Hostile mobs, and other players only where the server lets this one fight them. Never a teammate, a pet or a villager. */
    private static boolean mayHit(ServerPlayer player, LivingEntity other) {
        if (other instanceof ServerPlayer rival) {
            return rival != player && rival.isAlive() && !rival.isCreative() && !rival.isSpectator() && player.canHarmPlayer(rival) && !TeamFire.areFriends(player, rival);
        }
        return RuneTargets.isFoe(player, other);
    }

    /** Whether a friend's ring, or the player's own, stands round them. */
    private static boolean isHeld(ServerPlayer player) {
        for (ServerPlayer holder : player.serverLevel().players()) {
            UltimateState.Cast cast = holder.getExistingData(UltimateContent.STATE.get()).map(state -> state.cast).orElse(null);
            if (cast != null && cast.move == UltimateMove.HOLD_HERE && cast.centre.distanceToSqr(player.position()) <= RING * RING
                    && (holder == player || TeamRegistry.teamOf(holder.getUUID()).equals(TeamRegistry.teamOf(player.getUUID())))) {
                return true;
            }
        }
        return false;
    }

    /** While the Reaver is gone, nothing can choose them as its target. */
    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player
                && player.getExistingData(UltimateContent.STATE.get()).map(state -> state.cast != null && state.cast.move == UltimateMove.NOBODY_SAW).orElse(false)) {
            event.setCanceled(true);
        }
    }
}
