package com.ascension.combat.internal.finisher;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.mechanics.PhysicalDamage;
import com.ascension.combat.internal.mechanics.Stasis;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import com.ascension.combat.internal.ultimate.UltimateConfig;
import com.ascension.combat.internal.ultimate.Ultimates;
import com.ascension.core.api.journal.Journal;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Finishers, on the server (docs/progression/combat-spectacle.md section 5, approved by Sanchit): a mob that the next swing would kill anyway can be finished
 * instead, by sneaking and using the hand on it. Both stand still for a little over a second, it dies, and the player gets some health and charge back.
 *
 * <p>Whether a mob can be finished is asked when it is hurt, never on a timer (ADR-0007). A player's client is told of it once a blow and shows it a mark.
 */
public final class Finishers {

    /** Never to be finished, besides every boss: for pack makers. */
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, id("finisher_immune"));
    /** Weapons that take a mob apart from a distance instead of running it through. */
    private static final TagKey<Item> UNMAKES = TagKey.create(Registries.ITEM, id("unmaking"));
    private static final TagKey<Item> TWO_HANDED = TagKey.create(Registries.ITEM, id("finisher_two_handed"));

    static final int KILL = 16;
    static final int LENGTH = 24;
    /** Between one and the next. */
    static final int WAIT = 400;
    /** After one that was broken off. */
    static final int WAIT_BROKEN = 60;
    static final double REACH = 3.0;
    static final double MAGIC_REACH = 8.0;
    static final float HEAL = 0.05f;
    /** A blow above this share of the player's health breaks the hold. */
    static final float BREAKS = 0.15f;
    private static final double MARKED_FROM = 12.0;
    private static final double SLACK = 0.75;
    /** What a fully drawn arrow deals before the shooter's own Attack Damage is added. */
    private static final float ARROW = 6.0f;

    private static final ResourceLocation LOCK = id("finisher_lock");

    private Finishers() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, path);
    }

    public static void register(IEventBus bus) {
        bus.addListener(Finishers::onPlayerTick);
        bus.addListener(EventPriority.HIGHEST, Finishers::onIncomingDamage);
        bus.addListener(EventPriority.LOWEST, Finishers::onDamagePre);
        bus.addListener(Finishers::onDamagePost);
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && isFinishing(player)) {
                event.setCanceled(true);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && isFinishing(player)) {
                letGo(player, false);
            }
        });
    }

    private static FinisherState state(ServerPlayer player) {
        return player.getData(FinisherContent.STATE.get());
    }

    public static boolean isFinishing(ServerPlayer player) {
        return player.getExistingData(FinisherContent.STATE.get()).map(state -> state.hold != null).orElse(false);
    }

    private static boolean isHeld(LivingEntity mob) {
        return mob.getExistingData(FinisherContent.HELD.get()).map(held -> held.until > mob.level().getGameTime()).orElse(false);
    }

    // --- when ---

    /** Everything about the mob itself; not how weak it is. */
    static boolean canEverBeFinished(ServerPlayer player, LivingEntity mob) {
        return mob instanceof Mob && mob instanceof Enemy && mob.isAlive() && RuneTargets.isFoe(player, mob)
                && !mob.getType().is(Ultimates.BOSSES) && !mob.getType().is(Tags.EntityTypes.BOSSES) && !mob.getType().is(IMMUNE)
                && !mob.hasCustomName() && !((Mob) mob).isLeashed() && !mob.isPassenger() && !mob.isVehicle() && !mob.isInvulnerable()
                && mob.getBbWidth() <= 2.0f && mob.getBbHeight() <= 3.5f;
    }

    /** What this player's next swing, or fully drawn arrow, would take off it. */
    static float nextSwing(ServerPlayer player, LivingEntity mob) {
        ItemStack weapon = player.getMainHandItem();
        float raw = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) + (weapon.getItem() instanceof ProjectileWeaponItem ? ARROW : 0.0f);
        raw = EnchantmentHelper.modifyDamage(player.serverLevel(), weapon, mob, player.damageSources().playerAttack(player), raw);
        return raw * PhysicalDamage.passThrough(mob, player);
    }

    static boolean isWeakEnough(ServerPlayer player, LivingEntity mob) {
        return !player.getMainHandItem().isEmpty() && mob.getHealth() + mob.getAbsorptionAmount() <= nextSwing(player, mob);
    }

    /** Bows, the weapons that deal magic, and everybody whose main rune path is Aetherwright. */
    static boolean unmakes(ServerPlayer player) {
        ItemStack weapon = player.getMainHandItem();
        return weapon.getItem() instanceof ProjectileWeaponItem || weapon.is(UNMAKES) || path(player) == RunePath.AETHERWRIGHT.ordinal();
    }

    private static int path(ServerPlayer player) {
        return player.getData(CombatAttachments.RUNE_PAGE).page().primary().map(Enum::ordinal).orElse(-1);
    }

    private static boolean isFree(ServerPlayer player, FinisherState state) {
        return state.hold == null && player.level().getGameTime() >= state.readyAt && player.isAlive() && !player.isSpectator() && !Stasis.holds(player)
                && !Ultimates.isUsing(player);
    }

    // --- the grab ---

    /** The player asked for it. Everything is checked here, and nothing is said when it cannot be: the mark is gone, that is all. */
    public static boolean tryFinish(ServerPlayer player, int mobId) {
        FinisherState state = state(player);
        if (!UltimateConfig.FINISHERS.get() || !isFree(player, state) || !(player.level().getEntity(mobId) instanceof Mob mob)
                || !canEverBeFinished(player, mob) || isHeld(mob) || !isWeakEnough(player, mob)) {
            return false;
        }
        boolean magic = unmakes(player);
        double reach = (magic ? MAGIC_REACH : REACH) + SLACK;
        if (mob.getBoundingBox().distanceToSqr(player.getEyePosition()) > reach * reach || !player.hasLineOfSight(mob)) {
            return false;
        }
        state.hold = new FinisherState.Hold(mob.getId(), player.level().dimension(), magic);
        state.readyAt = player.level().getGameTime() + WAIT;
        mob.getData(FinisherContent.HELD.get()).until = player.level().getGameTime() + LENGTH;
        lock(player, true);
        lock(mob, true);
        player.stopUsingItem();
        Journal.entry(Journal.Mark.PLAY, "finisher").who(player).put("on", EntityType.getKey(mob.getType())).put("magic", magic).write();
        int style = magic ? 2 : player.getMainHandItem().is(TWO_HANDED) ? 1 : 0;
        new SpectaclePayload(SpectacleCue.FINISHER, mob.getId(), player.getId(), mob.position(), player.getLookAngle(), path(player), style).sendAround(player);
        return true;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isFinishing(player)) {
            return;
        }
        FinisherState.Hold hold = state(player).hold;
        hold.age++;
        if (!player.isAlive() || !player.level().dimension().equals(hold.level)) {
            letGo(player, false);
            return;
        }
        if (hold.age > KILL) {
            if (hold.age >= LENGTH) {
                letGo(player, true);
            }
            return;
        }
        // Somebody else may have killed it, or it was taken away: they get the kill, and this player is let go.
        if (!(player.level().getEntity(hold.mob) instanceof Mob mob) || !mob.isAlive() || mob.distanceToSqr(player) > 144.0) {
            letGo(player, false);
            return;
        }
        keepStill(mob, player);
        if (hold.age == KILL - 3) {
            player.swing(InteractionHand.MAIN_HAND, true);
        }
        if (hold.age == KILL) {
            finish(player, hold, mob);
        }
    }

    private static void keepStill(Mob mob, ServerPlayer player) {
        mob.getNavigation().stop();
        mob.setDeltaMovement(0.0, Math.min(0.0, mob.getDeltaMovement().y), 0.0);
        mob.getLookControl().setLookAt(player);
        if (mob instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
        }
    }

    /** The weapon's own blow, so that loot, experience, quests and runes see a kill like any other. */
    private static void finish(ServerPlayer player, FinisherState.Hold hold, Mob mob) {
        DamageSource source = hold.magic ? player.damageSources().indirectMagic(player, player) : player.damageSources().playerAttack(player);
        lock(mob, false);
        mob.invulnerableTime = 0;
        hold.killing = true;
        mob.hurt(source, Math.max(1.0f, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        hold.killing = false;
        if (mob.isAlive()) {
            letGo(player, false);                 // something saved it
            return;
        }
        player.heal(player.getMaxHealth() * HEAL);
        Ultimates.reward(player, HEAL);
    }

    /** Ends the hold. {@code done}: it went to its end; otherwise the mob is free again and nobody gets anything. */
    private static void letGo(ServerPlayer player, boolean done) {
        FinisherState state = state(player);
        FinisherState.Hold hold = state.hold;
        state.hold = null;
        lock(player, false);
        if (done) {
            return;
        }
        state.readyAt = player.level().getGameTime() + WAIT_BROKEN;
        ServerLevel level = player.server.getLevel(hold.level);
        if (level != null && level.getEntity(hold.mob) instanceof Mob mob) {
            mob.getData(FinisherContent.HELD.get()).until = 0;
            lock(mob, false);
        }
        new SpectaclePayload(SpectacleCue.FINISHER_END, hold.mob, player.getId(), player.position(), Vec3.ZERO, 0.0f, 0).sendAround(player);
    }

    private static void lock(LivingEntity entity, boolean on) {
        lock(entity, Attributes.MOVEMENT_SPEED, on);
        lock(entity, Attributes.JUMP_STRENGTH, on);
    }

    private static void lock(LivingEntity entity, Holder<Attribute> what, boolean on) {
        AttributeInstance value = entity.getAttribute(what);
        if (value != null) {
            value.removeModifier(LOCK);
            if (on) {
                value.addTransientModifier(new AttributeModifier(LOCK, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    // --- blows ---

    /** What is held does not hit back. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob mob && !mob.level().isClientSide && isHeld(mob)) {
            event.setCanceled(true);
        }
    }

    /** The finishing blow kills, whatever is left of the mob by then. */
    private static void onDamagePre(LivingDamageEvent.Pre event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && isFinishing(player)) {
            FinisherState.Hold hold = state(player).hold;
            if (hold.killing && hold.mob == event.getEntity().getId()) {
                event.setNewDamage(event.getEntity().getHealth() + event.getEntity().getAbsorptionAmount());
            }
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        if (hurt instanceof ServerPlayer player) {
            if (isFinishing(player) && state(player).hold.age < KILL && event.getNewDamage() > player.getMaxHealth() * BREAKS) {
                letGo(player, false);
            }
        } else if (UltimateConfig.FINISHERS.get() && hurt instanceof Enemy && hurt.isAlive() && hurt.level() instanceof ServerLevel level) {
            for (Player other : level.players()) {
                if (other instanceof ServerPlayer player && player.distanceToSqr(hurt) < MARKED_FROM * MARKED_FROM && isFree(player, state(player))
                        && canEverBeFinished(player, hurt) && isWeakEnough(player, hurt)) {
                    PacketDistributor.sendToPlayer(player, new SpectaclePayload(SpectacleCue.FINISHABLE, hurt.getId(), -1, hurt.position(), Vec3.ZERO,
                            (float) (unmakes(player) ? MAGIC_REACH : REACH), path(player) + 1));
                }
            }
        }
    }
}
