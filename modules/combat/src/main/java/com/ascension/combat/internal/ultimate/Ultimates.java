package com.ascension.combat.internal.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.growth.GrowthProgress;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.lingering.Lingering;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.mechanics.TrueDamage;
import com.ascension.combat.internal.mechanics.Movements;
import com.ascension.combat.internal.mechanics.Rooting;
import com.ascension.combat.internal.mechanics.TeamFire;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.core.api.TeamRegistry;
import com.ascension.core.api.journal.Journal;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.net.UltimateStatusPayload;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Ultimates, on the server: how they charge, when one may be used, and what each does (docs/progression/combat-spectacle.md section 4, approved by Sanchit
 * 2026-12-22). A player's rune path decides the move. What it looks like is the client's: it is told once, as it begins ({@link SpectacleCue#ULTIMATE}).
 *
 * <p>Foes are looked for when a blow falls, in a box, never on every tick (ADR-0007).
 */
public final class Ultimates {

    /** Who counts as a boss: an ultimate is true damage to them, and a second one within twenty seconds counts half. */
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "tier/boss"));

    private static final double SIGHT = UltimateMove.SIGHT;
    /** Room for what moved between the player's screen and the server. */
    private static final double SLACK = 2.0;
    private static final int REAVER_CUTS = 5;
    /**
     * Nobody Saw: from when those who are cut stand still, when the Reaver is put down past them, when all the cuts open (a tick later than it is seen, as with
     * Last Word), and when time goes on.
     */
    private static final int STILL = 6;
    private static final int PAST = 29;
    private static final int OPEN = 41;
    private static final int LET_GO = 44;
    /**
     * Falling Sky: from when they stand under the broken sky and look up, when its first splinter comes down, how many follow it every two ticks, and when the last does.
     * All but the last do nine hundredths of it each. A tick later than each is seen, as with the others.
     */
    private static final int LOOK_UP = 18;
    private static final int SPLINTER = 39;
    private static final int SPLINTERS = 7;
    private static final int LAST_SPLINTER = 55;
    private static final float SPLINTER_PART = 0.09f;
    private static final double RING = UltimateMove.HOLD_HERE.reach;
    /** Hold Here: when its wall stands, when it falls (a tick later than it is seen, as with the others), and how far out it falls. */
    private static final int WALL_STANDS = 13;
    private static final int WALL_FALLS = 72;
    private static final double WALL_REACH = 8.4;
    /** Hold Here: how near the middle of anybody comes who is not with them, so that not even an arm reaches through. Half of their own width comes on top. */
    private static final double WALL_KEEPS = 5.6;
    /**
     * Last Word: from when the ground holds whoever stands on the mark, when the great weapon lands, and when they are thrown. The last two are a tick later than
     * they are seen: whoever is hit turns red as soon as the news is there, and that was before the weapon was.
     */
    private static final int PRESS = 16;
    private static final int LAND = 31;
    private static final int THROW = 34;
    private static final ResourceLocation ROOTED = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "last_word_stance");
    /** How long the client counts by itself at most, in ticks. */
    private static final int AGAIN = 200;

    private Ultimates() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Ultimates::onPlayerTick);
        bus.addListener(EventPriority.LOW, Ultimates::onIncomingDamage);
        bus.addListener(Ultimates::onChangeTarget);
        bus.addListener(Ultimates::onKnockBack);
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && isBraced(player)) {
                event.setCanceled(true);
            }
        });
        bus.addListener(Ultimates::onClone);
        bus.addListener(Ultimates::onLoggedOut);
        bus.addListener(UltimateCommands::register);
    }

    private static UltimateState state(ServerPlayer player) {
        return player.getData(UltimateContent.STATE.get());
    }

    // --- charging ---

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UltimateState state = state(player);
        if (!UltimateConfig.ENABLED.get()) {
            state.path = -1;
            tell(player, state);
            return;
        }
        if (state.rest > 0) {
            state.rest--;
        } else if (state.charge < UltimateRules.FULL && player.level().getGameTime() < state.fightingUntil) {
            state.charge = UltimateRules.filled(state.charge, state.rest, true);
        }
        if (state.cast != null) {
            advance(player, state);
        }
        if (player.tickCount % 20 == 0) {
            state.path = player.getData(CombatAttachments.RUNE_PAGE).page().primary().filter(path -> !isLocked(player)).map(Enum::ordinal).orElse(-1);
        }
        tell(player, state);
    }

    /**
     * Tells the player's own client how the ring by the hotbar stands, if it would get it wrong by itself: it counts on from what it was last told. While
     * something moves it is told again every ten seconds, in case the two clocks have drifted.
     */
    private static void tell(ServerPlayer player, UltimateState state) {
        UltimateStatusPayload told = state.told;
        int ago = ++state.toldAgo;
        boolean filling = state.rest <= 0 && state.charge < UltimateRules.FULL && player.level().getGameTime() < state.fightingUntil;
        int charge = told.filling() ? Math.min(UltimateRules.FULL, told.charge() + ago) : told.charge();
        boolean moving = filling || state.rest > 0;
        if (state.path == told.path() && (state.path < 0 || filling == (told.filling() && charge < UltimateRules.FULL) && Math.abs(charge - state.charge) <= 2
                && Math.abs(Math.max(0, told.rest() - ago) - state.rest) <= 2) && !(moving && state.path >= 0 && ago >= AGAIN)) {
            return;
        }
        state.told = new UltimateStatusPayload(state.charge, state.rest, filling, state.path);
        state.toldAgo = 0;
        PacketDistributor.sendToPlayer(player, state.told);
    }

    /** A blow between the player and a hostile mob, either way, is a fight; falling down a hole is not. Bulwark's wall takes three quarters of what its friends would. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (Lingering.isBeat()) {
            return;
        }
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
        if (hurt instanceof ServerPlayer player) {
            event.setAmount(event.getAmount() * (isHeld(player) ? 0.25f : isBraced(player) ? 0.5f : 1.0f));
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
            player.getExistingData(UltimateContent.STATE.get()).filter(state -> state.cast != null).ifPresent(state -> {
                drop(player, state);
                over(player);
            });
        }
    }

    /** The move is done or broken off: they are free. */
    static void drop(ServerPlayer player, UltimateState state) {
        state.cast = null;
        Rooting.set(player, ROOTED, false);
    }

    private static void over(ServerPlayer player) {
        new SpectaclePayload(SpectacleCue.ULTIMATE_END, player.getId(), -1, player.position(), Vec3.ZERO, 0.0f, 0).sendAround(player);
    }

    // --- the key ---

    /** The key was let go. The server decides whether anything happens, and says why not. */
    public static void tryUse(ServerPlayer player, UseUltimatePayload aim) {
        if (!UltimateConfig.ENABLED.get() || !player.isAlive() || player.isSpectator() || com.ascension.combat.internal.mechanics.Stasis.holds(player)) {
            return;
        }
        String refusal = refusal(player);
        if (refusal != null) {
            player.displayClientMessage(Component.translatable("message.ascension_combat.ultimate." + refusal), true);
            return;
        }
        UltimateMove move = UltimateMove.of(player.getData(CombatAttachments.RUNE_PAGE).page().primary().orElseThrow());
        if (player.isPassenger() || !player.onGround()) {
            player.displayClientMessage(Component.translatable("message.ascension_combat.ultimate.no_ground"), true);
            return;
        }
        if (begin(player, move, aim)) {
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
        if (isLocked(player)) {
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

    /** Whether this player is in the middle of one. */
    public static boolean isUsing(ServerPlayer player) {
        return player.getExistingData(UltimateContent.STATE.get()).map(state -> state.cast != null).orElse(false);
    }

    /** Some charge for something well done: this share of a full one. Nothing while it rests. */
    public static void reward(ServerPlayer player, float share) {
        UltimateState state = state(player);
        if (UltimateConfig.ENABLED.get() && state.rest <= 0) {
            state.charge = Math.min(UltimateRules.FULL, state.charge + Math.round(UltimateRules.FULL * share));
        }
    }

    /** Full, and rested. The player's own client is told on the next tick. */
    static void fill(ServerPlayer player) {
        UltimateState state = state(player);
        state.charge = UltimateRules.FULL;
        state.rest = 0;
    }

    private static boolean isLocked(ServerPlayer player) {
        return RuneConfig.INSTANCE.unlocks.get() == RuneConfig.Unlocks.PROGRESSIVE && GrowthProgress.milestonesReached(player) < UltimateRules.MILESTONE;
    }

    private static boolean inStasis(ServerPlayer player) {
        long now = player.level().getGameTime();
        return player.getData(CombatAttachments.ZONIAS_HOURGLASS_STASIS).isActive(now) || player.getData(CombatAttachments.GUARDIAN_WING_STASIS).isActive(now);
    }

    /** Starts a move, or returns false when it would hit nobody, so that five minutes are never spent on air. */
    static boolean begin(ServerPlayer player, UltimateMove move) {
        return begin(player, move, UseUltimatePayload.AT_ONCE);
    }

    static boolean begin(ServerPlayer player, UltimateMove move, UseUltimatePayload aim) {
        UltimateState.Cast cast = new UltimateState.Cast(move, player.level().dimension(), player.position());
        switch (move) {
            case LAST_WORD, FALLING_SKY -> {
                Optional<LivingEntity> target = aim.spot().isEmpty() ? best(player, move.reach)
                        : Optional.ofNullable(player.level().getEntity(aim.target())).filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast)
                                .filter(foe -> mayHit(player, foe) && foe.distanceTo(player) <= SIGHT + SLACK && player.hasLineOfSight(foe));
                if (target.isPresent()) {
                    cast.target = target.get().getId();
                    cast.centre = target.get().position();
                } else if (aim.spot().isPresent() && canLayOn(player, aim.spot().get()) && !foes(player, aim.spot().get(), move.reach).isEmpty()) {
                    // Laid on the ground among them: it goes along with the nearest one, or whoever walks would have left it before it lands.
                    Vec3 spot = aim.spot().get();
                    LivingEntity nearest = Collections.min(foes(player, spot, move.reach), Comparator.comparingDouble(foe -> foe.distanceToSqr(spot)));
                    cast.target = nearest.getId();
                    cast.beside = spot.subtract(nearest.position());
                    cast.centre = spot;
                } else {
                    return false;
                }
            }
            case NOBODY_SAW -> {
                List<LivingEntity> near = foes(player, player.position(), move.reach).stream().filter(player::hasLineOfSight) // or a wall would be no wall
                        .sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(REAVER_CUTS).toList();
                if (near.isEmpty()) {
                    return false;
                }
                // Straight through them, the nearest first; where they stand all round, the way they look.
                Vec3 middle = near.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / near.size()).subtract(player.position()).multiply(1.0, 0.0, 1.0);
                boolean before = middle.length() > 1.2;
                cast.way = before ? middle.normalize() : Vec3.directionFromRotation(0.0f, player.getYRot());
                cast.centre = player.position().add(before ? middle : cast.way);
                near.stream().sorted(Comparator.comparingDouble(foe -> foe.position().subtract(player.position()).dot(cast.way))).forEach(foe -> cast.path.add(foe.getId()));
                // With fewer than five about, round again: always five cuts, and each foe takes no more for being cut twice.
                for (int i = 0; cast.path.size() < REAVER_CUTS; i++) {
                    cast.path.add(cast.path.get(i));
                }
                for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SIGHT), mob -> mob.getTarget() == player)) {
                    mob.setTarget(null);
                }
            }
            case HOLD_HERE -> {
            }
        }
        Journal.entry(Journal.Mark.PLAY, "ultimate").who(player).put("move", move.name().toLowerCase(Locale.ROOT)).write();
        state(player).cast = cast;
        Rooting.set(player, ROOTED, true); // their own body does it, from its first tick to its last
        new SpectaclePayload(SpectacleCue.ULTIMATE, player.getId(), cast.target, cast.centre, player.getLookAngle(), 1.0f, move.ordinal()).sendAround(player);
        if (move == UltimateMove.NOBODY_SAW) {
            for (int i = 0; i < cast.path.size(); i++) {
                Entity foe = player.level().getEntity(cast.path.get(i));
                if (foe != null) {
                    new SpectaclePayload(SpectacleCue.ULTIMATE_CUT, foe.getId(), player.getId(), foe.position(), cast.way, 1.0f, i + 1).sendAround(player);
                }
            }
        }
        return true;
    }

    /** A place that somebody aimed at counts if they could have: near enough, and in their sight. The client's word is not taken for it. */
    private static boolean canLayOn(ServerPlayer player, Vec3 spot) {
        Vec3 over = spot.add(0.0, 1.0, 0.0);
        return spot.distanceToSqr(player.position()) <= (SIGHT + SLACK) * (SIGHT + SLACK)
                && player.level().clip(new ClipContext(player.getEyePosition(), over, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /** For a short tap: what the player looks at; or else, of those in front of them, the one with the most others round it; or else the nearest. */
    private static Optional<LivingEntity> best(ServerPlayer player, double radius) {
        Vec3 eye = player.getEyePosition();
        Vec3 reach = player.getLookAngle().scale(SIGHT);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(reach), player.getBoundingBox().expandTowards(reach).inflate(1.0),
                entity -> entity instanceof LivingEntity living && mayHit(player, living) && player.hasLineOfSight(living), SIGHT * SIGHT);
        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return Optional.of(living);
        }
        List<LivingEntity> near = foes(player, player.position(), SIGHT * 2 / 3).stream().filter(player::hasLineOfSight).toList();
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        Optional<LivingEntity> ahead = near.stream().filter(foe -> foe.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize().dot(look) > 0.5)
                .max(Comparator.comparingDouble(foe -> near.stream().filter(other -> distanceToBox(other.getBoundingBox(), foe.position()) <= radius).count()
                        - 0.08 * player.distanceTo(foe)));
        return ahead.isPresent() ? ahead : near.stream().filter(foe -> foe.distanceTo(player) <= SIGHT / 2).min(Comparator.comparingDouble(player::distanceToSqr));
    }

    // --- while it plays ---

    private static void advance(ServerPlayer player, UltimateState state) {
        UltimateState.Cast cast = state.cast;
        if (!player.isAlive() || !player.level().dimension().equals(cast.level)) { // or it would fall upon whoever stands at the same place in the other world
            drop(player, state);
            over(player);
            return;
        }
        cast.age++;
        if (cast.target >= 0 && player.level().getEntity(cast.target) instanceof LivingEntity target && target.isAlive()) {
            cast.centre = target.position().add(cast.beside);
        }
        switch (cast.move) {
            case LAST_WORD -> {
                if (cast.age == LAND) {
                    strikeAll(player, cast, cast.move.reach, 1.0f);
                }
                if (cast.age >= PRESS && cast.age < THROW) {
                    if (cast.age < LAND) {
                        cast.path.clear();
                        foes(player, cast.centre, cast.move.reach).forEach(foe -> cast.path.add(foe.getId()));
                    }
                    hold(player, cast); // after the blow, whose own push would move them while everything holds still
                } else if (cast.age == THROW) {
                    throwOut(player, cast, 1.0);
                }
            }
            case NOBODY_SAW -> {
                if (cast.age == PAST) {
                    stepPast(player, cast);
                }
                if (cast.age == OPEN) {
                    for (int id : Set.copyOf(cast.path)) {
                        if (player.level().getEntity(id) instanceof LivingEntity foe && mayHit(player, foe)) {
                            strike(player, cast, foe, 1.0f);
                        }
                    }
                }
                if (cast.age >= STILL && cast.age < LET_GO) {
                    hold(player, cast);
                } else if (cast.age == LET_GO) {
                    throwOut(player, cast, 0.45);
                }
            }
            case FALLING_SKY -> {
                int since = cast.age - SPLINTER;
                if (since >= 0 && since % 2 == 0 && since / 2 < SPLINTERS) {
                    strikeAll(player, cast, cast.move.reach, SPLINTER_PART);
                } else if (cast.age == LAST_SPLINTER) {
                    strikeAll(player, cast, cast.move.reach, 1.0f - SPLINTERS * SPLINTER_PART);
                }
                if (cast.age >= LOOK_UP && cast.age < LAST_SPLINTER) {
                    if (cast.age % 4 == 0) {
                        cast.path.clear();
                        foes(player, cast.centre, cast.move.reach).forEach(foe -> cast.path.add(foe.getId()));
                    }
                    hold(player, cast);
                    lookUp(player, cast);
                } else if (cast.age == LAST_SPLINTER) {
                    throwOut(player, cast, 0.6);
                }
            }
            case HOLD_HERE -> {
                if (cast.age >= WALL_STANDS && cast.age < WALL_FALLS && cast.age % 2 == 1) {
                    keepOut(player, cast);
                }
                if (cast.age == WALL_FALLS) {
                    strikeAll(player, cast, WALL_REACH, 1.0f);
                    cast.path.clear();
                    foes(player, cast.centre, WALL_REACH).forEach(foe -> cast.path.add(foe.getId()));
                } else if (cast.age == WALL_FALLS + 2) {
                    throwOut(player, cast, 0.8);
                }
            }
        }
        if (cast.age >= cast.move.length) {
            drop(player, state);
        }
    }

    /** Whoever is about to be hit stands still until it is done. Bosses do as they like. */
    private static void hold(ServerPlayer player, UltimateState.Cast cast) {
        for (int id : cast.path) {
            if (player.level().getEntity(id) instanceof Mob mob && !mob.getType().is(BOSSES)) {
                mob.getNavigation().stop();
                mob.setDeltaMovement(0.0, Math.min(0.0, mob.getDeltaMovement().y), 0.0);
                if (mob instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                }
            }
        }
    }

    /** Nobody gets through the wall: whoever stands in it or against it is set back outside. Bosses do as they like. */
    private static void keepOut(ServerPlayer player, UltimateState.Cast cast) {
        for (LivingEntity foe : foes(player, cast.centre, WALL_KEEPS)) {
            if (foe instanceof Mob mob && !mob.getType().is(BOSSES)) {
                Vec3 out = mob.position().subtract(cast.centre).multiply(1.0, 0.0, 1.0);
                double far = out.length();
                out = far < 0.1 ? player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : out.scale(1.0 / far);
                double hard = Math.clamp(0.16 * (WALL_KEEPS + 0.5 * mob.getBbWidth() - far), 0.0, 0.7);
                if (hard == 0.0) {
                    continue;
                }
                mob.setDeltaMovement(out.x * hard, Math.max(mob.getDeltaMovement().y, hard > 0.3 ? 0.18 : 0.0), out.z * hard);
                mob.hurtMarked = true;
            }
        }
    }

    private static void lookUp(ServerPlayer player, UltimateState.Cast cast) {
        for (int id : cast.path) {
            if (player.level().getEntity(id) instanceof Mob mob) {
                mob.getLookControl().setLookAt(cast.centre.x, cast.centre.y + 14.0, cast.centre.z, 30.0f, 60.0f);
            }
        }
    }

    /** The living and the dead alike, away from where it landed; the nearer, the harder. */
    private static void throwOut(ServerPlayer player, UltimateState.Cast cast, double strength) {
        for (int id : cast.path) {
            if (player.level().getEntity(id) instanceof Mob mob && !mob.getType().is(BOSSES)) {
                Vec3 out = mob.position().subtract(cast.centre).multiply(1.0, 0.0, 1.0);
                double far = out.length();
                out = far < 0.1 ? player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : out.scale(1.0 / far);
                double hard = strength * Math.max(0.0, 1.0 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) * (1.0 - Math.min(0.6, far / 8.0));
                mob.setDeltaMovement(out.x * 0.75 * hard, 0.55 * hard, out.z * 0.75 * hard);
                mob.hasImpulse = true;
                mob.hurtMarked = true;
            }
        }
    }

    /** Whether they are in the middle of a move that their own body does: nothing moves them, and blows count half. */
    private static boolean isBraced(ServerPlayer player) {
        return player.getExistingData(UltimateContent.STATE.get()).map(state -> state.cast != null).orElse(false);
    }

    private static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isBraced(player)) {
            event.setCanceled(true);
        }
    }

    /** Past the furthest of them, looking back at them, wherever there is room to stand and the way is free; or else they stay where they are. */
    private static void stepPast(ServerPlayer player, UltimateState.Cast cast) {
        List<LivingEntity> furthest = cast.path.stream().distinct().map(player.level()::getEntity).filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast)
                .sorted(Comparator.comparingDouble(foe -> -foe.position().dot(cast.way))).toList();
        for (LivingEntity last : furthest) {
            for (double room : new double[] {2.3, 1.5}) {
                for (float turn : new float[] {0.0f, 0.45f, -0.45f, 0.95f, -0.95f, 1.6f, -1.6f}) {
                    Vec3 out = cast.way.yRot(turn);
                    Vec3 spot = footing(player, last, out.scale(0.5 * last.getBbWidth() + room));
                    if (spot != null) {
                        player.teleportTo(player.serverLevel(), spot.x, spot.y, spot.z, (float) Math.toDegrees(Math.atan2(out.x, -out.z)), 0.0f);
                        Movements.moved(player);
                        return;
                    }
                }
            }
        }
    }

    /** Where the player can stand this far from somebody, a step higher or two lower at most; null if a wall is between, or there is nothing to stand on. */
    private static @Nullable Vec3 footing(ServerPlayer player, LivingEntity by, Vec3 off) {
        Vec3 from = by.position().add(0.0, 1.1, 0.0);
        Vec3 over = from.add(off);
        double deep = 3.2;
        Sight down = Sight.along(player.level(), over, over.add(0.0, -deep, 0.0), ClipContext.Block.COLLIDER, player);
        if (down.block() == null || Sight.along(player.level(), from, over, ClipContext.Block.COLLIDER, player).block() != null) {
            return null;
        }
        Vec3 spot = over.add(0.0, 0.01 - deep * down.share(), 0.0);
        boolean free = player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(spot))
                && !player.level().getFluidState(BlockPos.containing(spot)).is(FluidTags.LAVA);
        return free ? spot : null;
    }

    private static void strikeAll(ServerPlayer player, UltimateState.Cast cast, double radius, float part) {
        for (LivingEntity foe : foes(player, cast.centre, radius)) {
            strike(player, cast, foe, part);
        }
    }

    /** One blow. {@code part} is how much of the whole ultimate it is. */
    private static void strike(ServerPlayer player, UltimateState.Cast cast, LivingEntity foe, float part) {
        float damage = part * UltimateRules.damage(cast.move, UltimateRules.Stats.of(player));
        DamageSource source = player.damageSources().indirectMagic(player, player);
        striking = true;
        had = foe.getHealth();
        try {
            if (foe.getType().is(BOSSES)) {
                // Nobody's own hand struck it, so Ignis has nobody to parry.
                TrueDamage.strike(foe, new DamageSource(source.typeHolder(), null, player, player.position()), damage * share(cast, foe));
            } else {
                MagicDamage.applyStrike(foe, source, foe instanceof Player ? UltimateRules.againstPlayer(damage, foe.getMaxHealth(), part) : damage);
            }
        } finally {
            striking = false;
        }
    }

    /** Set for the length of one blow, on the server's thread only. */
    private static boolean striking;
    /** The health of whoever it falls on, before it. */
    private static float had;

    /**
     * Whether the damage being dealt now is an ultimate's own blow. It is not a hit with the weapon, only drawn as one: eight falling stars that each set off
     * what the weapon does on a hit would take several times what an ultimate may.
     */
    public static boolean isStriking() {
        return striking;
    }

    /** What a hit of this much really took, for whoever heals from what they deal: an ultimate does hundreds to a zombie that has twenty. Any other hit is as it was. */
    public static float taken(float damage) {
        return striking ? Math.min(damage, had) : damage;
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
