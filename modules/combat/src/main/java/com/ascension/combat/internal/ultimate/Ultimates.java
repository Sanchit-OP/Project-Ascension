package com.ascension.combat.internal.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.growth.GrowthProgress;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.lingering.Lingering;
import com.ascension.combat.internal.mechanics.MagicDamage;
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
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.net.UltimateStatusPayload;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.spectacle.SpectacleCue;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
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

/**
 * Ultimates, on the server: how they charge, when one may be used, and what each does (docs/progression/combat-spectacle.md section 4, approved by Sanchit
 * 2026-12-22). A player's rune path decides the move. What it looks like is the client's: it is told once, as it begins ({@link SpectacleCue#ULTIMATE}).
 *
 * <p>Foes are looked for when a blow falls, in a box, never on every tick (ADR-0007).
 */
public final class Ultimates {

    /** Who counts as a boss: eight hundredths of its health, instead of a multiple of the attacker's own damage. */
    public static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "tier/boss"));

    private static final double SIGHT = UltimateMove.SIGHT;
    /** Room for what moved between the player's screen and the server. */
    private static final double SLACK = 2.0;
    private static final int REAVER_CUTS = 5;
    /** How many ticks before a cut everybody is told of it, so that the blade arrives with the blow. */
    private static final int CUT_LEAD = 4;
    private static final int LIGHTS = 8;
    private static final double RING = UltimateMove.HOLD_HERE.reach;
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

    /** A blow between the player and a hostile mob, either way, is a fight; falling down a hole is not. Bulwark's ring halves what its friends take. */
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
        if (hurt instanceof ServerPlayer player && (isHeld(player) || isBraced(player))) {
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
        if (move == UltimateMove.LAST_WORD && (player.isPassenger() || !player.onGround())) {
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
        UltimateState.Cast cast = new UltimateState.Cast(move, player.position());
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
                foes(player, player.position(), move.reach).stream().sorted(Comparator.comparingDouble(player::distanceToSqr)).limit(REAVER_CUTS)
                        .forEach(foe -> cast.path.add(foe.getId()));
                if (cast.path.isEmpty()) {
                    return false;
                }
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
        Rooting.set(player, ROOTED, move == UltimateMove.LAST_WORD);
        new SpectaclePayload(SpectacleCue.ULTIMATE, player.getId(), cast.target, cast.centre, player.getLookAngle(), 1.0f, move.ordinal()).sendAround(player);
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
        if (!player.isAlive()) {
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
                    press(player, cast); // after the blow, whose own push would move them while everything holds still
                } else if (cast.age == THROW) {
                    throwOut(player, cast);
                }
            }
            case NOBODY_SAW -> {
                if (cast.age % 8 == 8 - CUT_LEAD && cast.age / 8 < cast.path.size() && player.level().getEntity(cast.path.get(cast.age / 8)) instanceof LivingEntity next) {
                    new SpectaclePayload(SpectacleCue.ULTIMATE_CUT, next.getId(), player.getId(), next.position(), player.getLookAngle(), 1.0f, cast.age / 8 + 1)
                            .sendAround(player);
                }
                if (cast.age % 8 == 0 && cast.age / 8 <= cast.path.size()
                        && player.level().getEntity(cast.path.get(cast.age / 8 - 1)) instanceof LivingEntity foe && mayHit(player, foe)) {
                    cast.centre = foe.position();
                    cast.target = foe.getId();
                    strike(player, cast, foe, 1.0f / Collections.frequency(cast.path, foe.getId()));
                }
                if (cast.age == cast.move.length - 2) {
                    stepOutBehind(player, cast);
                }
            }
            case FALLING_SKY -> {
                if (cast.age >= 18 && (cast.age - 18) % 4 == 0 && (cast.age - 18) / 4 < LIGHTS) {
                    strikeAll(player, cast, cast.move.reach, 1.0f / LIGHTS);
                }
            }
            case HOLD_HERE -> {
                if (cast.age == cast.move.length) {
                    strikeAll(player, cast, RING + 1.0, 1.0f);
                }
            }
        }
        if (cast.age >= cast.move.length) {
            drop(player, state);
        }
    }

    /** What stands on the mark cannot leave it any more, and stands still while everything does. Bosses do as they like. */
    private static void press(ServerPlayer player, UltimateState.Cast cast) {
        if (cast.age < LAND) {
            cast.path.clear();
            foes(player, cast.centre, cast.move.reach).stream().filter(foe -> foe instanceof Mob && !foe.getType().is(BOSSES)).forEach(foe -> cast.path.add(foe.getId()));
        }
        for (int id : cast.path) {
            if (player.level().getEntity(id) instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setDeltaMovement(0.0, Math.min(0.0, mob.getDeltaMovement().y), 0.0);
                if (mob instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                }
            }
        }
    }

    /** The living and the dead alike, away from where it landed; the nearer, the harder. */
    private static void throwOut(ServerPlayer player, UltimateState.Cast cast) {
        for (int id : cast.path) {
            if (player.level().getEntity(id) instanceof Mob mob) {
                Vec3 out = mob.position().subtract(cast.centre).multiply(1.0, 0.0, 1.0);
                double far = out.length();
                out = far < 0.1 ? player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : out.scale(1.0 / far);
                double hard = Math.max(0.0, 1.0 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) * (1.0 - Math.min(0.6, far / 8.0));
                mob.setDeltaMovement(out.x * 0.75 * hard, 0.55 * hard, out.z * 0.75 * hard);
                mob.hasImpulse = true;
                mob.hurtMarked = true;
            }
        }
    }

    /** Whether they stand over their weapon in the ground: nothing moves them, and blows count half. */
    private static boolean isBraced(ServerPlayer player) {
        return player.getExistingData(UltimateContent.STATE.get()).map(state -> state.cast != null && state.cast.move == UltimateMove.LAST_WORD).orElse(false);
    }

    private static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isBraced(player)) {
            event.setCanceled(true);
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
        striking = true;
        try {
            MagicDamage.applyStrike(foe, player.damageSources().indirectMagic(player, player), damage);
        } finally {
            striking = false;
        }
    }

    /** Set for the length of one blow, on the server's thread only. */
    private static boolean striking;

    /**
     * Whether the damage being dealt now is an ultimate's own blow. It is not a hit with the weapon, only drawn as one: eight falling stars that each set off
     * what the weapon does on a hit would take several times what an ultimate may.
     */
    public static boolean isStriking() {
        return striking;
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
