package com.ascension.combat.internal.weapons;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import net.minecraft.core.particles.ParticleTypes;
import com.ascension.combat.internal.mechanics.Presence;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.mechanics.ItemAbilities;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.mechanics.Dash;
import com.ascension.combat.internal.mechanics.DurationState;
import com.ascension.combat.internal.mechanics.LastDamageTarget;
import com.ascension.combat.internal.net.AbilityCooldownSyncPayload;
import com.ascension.combat.internal.net.AbilityKey;
import com.ascension.combat.internal.net.DashPayload;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.ultimate.Ultimates;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Galeforce's identity (docs/technical/combat-api.md section 6), revised by Sanchit 2026-09-08:
 * a dash that triggers a homing shot at the lowest-HP nearby target, or whoever the wielder last
 * dealt damage to if that's more recent, dealing bonus physical damage scaling with the target's
 * missing HP. On a cooldown.
 *
 * <p><b>Input, revised again 2026-09-20.</b> Originally gated on {@code sneak + right-click},
 * cancelling {@code PlayerInteractEvent.RightClickItem} so vanilla's own bow-draw never started on
 * that click. Dropped after Sanchit's test found the dash simply never fired: sneaking while aiming
 * at an entity (exactly when you'd want a targeted dash) routes through a different interaction
 * event entirely, one this listener never sees, so the whole combination was unreliable by
 * construction, not just awkward. {@link #tryActivate} is the held-item ability key's entry point
 * (the chest and legs keys fire other items, never this one). Plain right-click stays untouched
 * vanilla bow behaviour either way.
 *
 * <p><b>Cooldown, also revised 2026-09-20.</b> Sanchit's next test found the bow itself unusable
 * for the whole cooldown after one activation. It had always tracked the cooldown via vanilla
 * {@code ItemCooldowns} on the item, which gates the item's entire right-click use, not just this
 * active &mdash; and a bow's own ordinary draw goes through that same path (unlike a sword's
 * left-click attack, which never touches it). Moved to a private cooldown ({@link
 * CombatAttachments#GALEFORCE_COOLDOWN}), the same fix and the same reasoning as {@link
 * HeartwoodOfPallasEffects}'s own fourth pass, paired with the same {@link
 * com.ascension.combat.client.AbilityCooldownDecorator} for the hotbar swipe.
 *
 * <p><b>The dash is real movement</b> ({@link Dash}) since 2026-12-24: six blocks in a quarter of a second, carried by the player's own client and
 * stopped by whatever stops a walk. Before that it was a teleport, because the first dash never moved anybody; {@link Dash} says why.
 *
 * <p><b>The shot is spawned directly</b>, not read off the wielder's next normal release: it's
 * aimed at the resolved target (or the wielder's look direction if none is found) the instant the
 * dash fires, tagged via {@link CombatAttachments#GALEFORCE_EMPOWERED} on the arrow entity itself,
 * and then steered toward its target every server tick ({@link #onServerTick}) for as long as both
 * the arrow and the target stay valid &mdash; true homing, not a one-time aim-and-forget, done by
 * nudging a plain vanilla {@link Arrow}'s velocity rather than a bespoke projectile entity.
 *
 * <p><b>Target selection.</b> {@link CombatAttachments#GALEFORCE_LAST_TARGET} is updated in {@link
 * #onDamagePost} for every hit the wielder lands with <em>any</em> weapon, not just this one, and
 * is preferred if it's still alive and within the catalog's usual 5s window; otherwise {@link
 * #findTarget} scans nearby living entities for the lowest current HP.
 */
public final class GaleforceEffects {

    /** Blocks, if nothing is in the way: Sanchit's own "at least 6 blocks". */
    private static final double DASH_DISTANCE = 6.0;

    private static final float MISSING_HEALTH_BONUS_PERCENT = 0.25f;
    private static final int COOLDOWN_TICKS = 160;
    private static final long LAST_TARGET_WINDOW_TICKS = 100L;
    private static final double NEARBY_SCAN_RADIUS = 16.0;
    private static final double HOMING_TURN_FACTOR = 0.2;
    private static final float ARROW_VELOCITY = 3.0f;
    private static final float ARROW_INACCURACY = 1.0f;

    private static final Map<UUID, HomingLink> HOMING_ARROWS = new HashMap<>();

    private GaleforceEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(GaleforceEffects::onIncomingDamage);
        bus.addListener(GaleforceEffects::onDamagePost);
        bus.addListener(GaleforceEffects::onServerTick);
    }

    /** Entry point for the held-item ability key -- see this class's own javadoc for why. */
    public static void tryActivate(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(CombatContent.GALEFORCE.get())) {
            return;
        }

        long now = player.level().getGameTime();
        DurationState cooldown = player.getData(CombatAttachments.GALEFORCE_COOLDOWN);
        if (cooldown.isActive(now) || !Dash.possible(player)) {
            return;
        }

        ItemStack ammo = player.getProjectile(stack);
        if (ammo.isEmpty()) {
            return;
        }

        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        LivingEntity target = findTarget(player, level);
        Presence.dash(player, SpectacleContent.GALEFORCE_DASH.get(), ParticleTypes.CLOUD, 20, 0.4);
        Dash.forward(player, DASH_DISTANCE, DashPayload.Trail.WIND);
        fireHomingShot(player, level, stack, ammo, target);

        int cooldownTicks = ItemAbilities.cooldown(player, COOLDOWN_TICKS);
        cooldown.activateUntil(now + cooldownTicks);
        PacketDistributor.sendToPlayer(
                player, new AbilityCooldownSyncPayload(AbilityKey.GALEFORCE, now + cooldownTicks, cooldownTicks));
    }

    private static LivingEntity findTarget(ServerPlayer player, ServerLevel level) {
        LastDamageTarget lastTarget = player.getData(CombatAttachments.GALEFORCE_LAST_TARGET);
        long now = level.getGameTime();
        if (lastTarget.isValid(now, LAST_TARGET_WINDOW_TICKS)
                && level.getEntity(lastTarget.targetId()) instanceof LivingEntity remembered
                && remembered.isAlive()) {
            return remembered;
        }

        LivingEntity lowestHealth = null;
        for (LivingEntity candidate
                : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(NEARBY_SCAN_RADIUS))) {
            if (candidate == player || !candidate.isAlive()) {
                continue;
            }
            if (lowestHealth == null || candidate.getHealth() < lowestHealth.getHealth()) {
                lowestHealth = candidate;
            }
        }
        return lowestHealth;
    }

    private static void fireHomingShot(
            ServerPlayer player, ServerLevel level, ItemStack weapon, ItemStack ammo, LivingEntity target) {
        ItemStack pickupStack = ammo.copyWithCount(1);
        if (!player.hasInfiniteMaterials()) {
            ammo.shrink(1);
        }

        Arrow arrow = new Arrow(level, player, pickupStack, weapon);
        Vec3 origin = atTheBow(player, level);
        Vec3 aim = target != null ? target.getBoundingBox().getCenter() : player.getEyePosition().add(player.getLookAngle().scale(32.0));
        Vec3 direction = aim.subtract(origin).normalize();
        arrow.setPos(origin);
        arrow.shoot(direction.x, direction.y, direction.z, ARROW_VELOCITY, ARROW_INACCURACY);
        level.addFreshEntity(arrow);

        arrow.getData(CombatAttachments.GALEFORCE_EMPOWERED).arm();
        if (target != null) {
            HOMING_ARROWS.put(arrow.getUUID(), new HomingLink(level.dimension(), target.getUUID()));
        }
    }

    /**
     * Where the bow is held. From the eyes, as the game's bows shoot, the dasher follows their own arrow so closely that its feathers fill the middle of
     * the view for two ticks. Close to a wall it does leave from the eyes, or it would start inside the wall.
     */
    private static Vec3 atTheBow(ServerPlayer player, ServerLevel level) {
        Vec3 eyes = player.getEyePosition();
        Vec3 aside = Vec3.directionFromRotation(0.0f, player.getYRot() + (player.getMainArm() == HumanoidArm.RIGHT ? 90.0f : -90.0f));
        Vec3 bow = eyes.add(aside.scale(0.45)).add(0.0, -0.3, 0.0);
        Vec3 reach = eyes.add(aside.scale(0.75)).add(0.0, -0.3, 0.0);
        return level.clip(new ClipContext(eyes, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS ? bow : eyes;
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (Ultimates.isStriking() || event.getAmount() <= 0.0f) {
            return;
        }

        DamageSource source = event.getSource();
        ItemStack weapon = source.getWeaponItem();
        if (weapon == null || !weapon.is(CombatContent.GALEFORCE.get())) {
            return;
        }

        if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) {
            return;
        }

        if (!arrow.getData(CombatAttachments.GALEFORCE_EMPOWERED).isArmed()) {
            return;
        }

        float missingHealth = event.getEntity().getMaxHealth() - event.getEntity().getHealth();
        if (missingHealth > 0.0f) {
            float attackDamage = AbilityScaling.attackDamage(source.getEntity());
            float bonus = missingHealth
                    * (MISSING_HEALTH_BONUS_PERCENT + AbilityScaling.GALEFORCE_MISSING_HP_PER_AD * attackDamage);
            event.setAmount(event.getAmount() + bonus);
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        if (Ultimates.isStriking() || event.getNewDamage() <= 0.0f) {
            return;
        }

        if (!(event.getSource().getEntity() instanceof Player attacker)) {
            return;
        }

        attacker.getData(CombatAttachments.GALEFORCE_LAST_TARGET)
                .record(event.getEntity().getUUID(), attacker.level().getGameTime());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (HOMING_ARROWS.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, HomingLink>> iterator = HOMING_ARROWS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, HomingLink> entry = iterator.next();
            ServerLevel level = event.getServer().getLevel(entry.getValue().level());
            if (level == null) {
                iterator.remove();
                continue;
            }

            if (!(level.getEntity(entry.getKey()) instanceof AbstractArrow arrow) || arrow.isRemoved()) {
                iterator.remove();
                continue;
            }

            if (!(level.getEntity(entry.getValue().targetId()) instanceof LivingEntity target)
                    || !target.isAlive()) {
                iterator.remove();
                continue;
            }

            steerToward(arrow, target);
        }
    }

    private static void steerToward(AbstractArrow arrow, LivingEntity target) {
        Vec3 currentVelocity = arrow.getDeltaMovement();
        double speed = currentVelocity.length();
        if (speed < 1.0E-4) {
            return;
        }

        Vec3 desiredDirection = target.getBoundingBox().getCenter().subtract(arrow.position()).normalize();
        Vec3 currentDirection = currentVelocity.scale(1.0 / speed);
        Vec3 blended = currentDirection
                .scale(1.0 - HOMING_TURN_FACTOR)
                .add(desiredDirection.scale(HOMING_TURN_FACTOR))
                .normalize();
        arrow.setDeltaMovement(blended.scale(speed));
    }

    private record HomingLink(ResourceKey<Level> level, UUID targetId) {
    }
}
