package com.ascension.combat.internal.finisher;

import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.ultimate.UltimateConfig;
import java.util.function.BiConsumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Finishers on a real server with a stand-in player: a part of the damage checks. */
public final class FinisherChecks {

    private FinisherChecks() {
    }

    public static void run(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        boolean before = UltimateConfig.FINISHERS.get();
        Vec3 came = player.position();
        player.teleportTo(came.x, 260.0, came.z);
        Vec3 home = player.position();
        FinisherState state = player.getData(FinisherContent.STATE.get());
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.VEIGOS_BLADE.get()));
        Vec3 near = home.add(2.0, 0.0, 0.0);
        try {
            UltimateConfig.FINISHERS.set(true);
            state.readyAt = 0;
            Mob zombie = spawn(level, EntityType.ZOMBIE, near);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000.0);
            zombie.setHealth(zombie.getMaxHealth());
            expect.accept("a healthy mob cannot be finished", !Finishers.tryFinish(player, zombie.getId()) && state.hold == null);

            float swing = Finishers.nextSwing(player, zombie);
            zombie.setHealth(swing * 1.05f);
            expect.accept("nor one that the next swing would leave alive (" + swing + ")", !Finishers.tryFinish(player, zombie.getId()));
            zombie.setHealth(swing * 0.95f);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float hurt = player.getHealth();
            expect.accept("one that it would kill can", Finishers.tryFinish(player, zombie.getId()) && state.hold != null);
            expect.accept("both stand still", player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0 && zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0);
            var blow = new LivingIncomingDamageEvent(player, new DamageContainer(level.damageSources().mobAttack(zombie), 5.0f));
            NeoForge.EVENT_BUS.post(blow);
            expect.accept("what is held does not hit back", blow.isCanceled());
            tick(player, FinishStyle.SWORD.kill - 1);
            expect.accept("it still lives a tick before the blow", zombie.isAlive());
            player.invulnerableTime = 0;
            player.hurt(level.damageSources().generic(), player.getMaxHealth() * 0.30f);
            expect.accept("after the cut not even a hard blow saves it", state.hold != null);
            hurt = player.getHealth();
            tick(player, 1);
            expect.accept("and is dead after it, by this player's hand", zombie.isDeadOrDying() && zombie.getKillCredit() == player);
            float healed = player.getHealth() - hurt;
            expect.accept("it gives a twentieth of the health back (" + healed + ")", healed >= player.getMaxHealth() * Finishers.HEAL * 0.99f);
            tick(player, FinishStyle.SWORD.length);
            expect.accept("then the player walks again", state.hold == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed);

            Mob second = weak(level, player, EntityType.ZOMBIE, near);
            expect.accept("not twice within twenty seconds", !Finishers.tryFinish(player, second.getId()));
            state.readyAt = 0;
            UltimateConfig.FINISHERS.set(false);
            expect.accept("not at all when the server has them off", !Finishers.tryFinish(player, second.getId()));
            UltimateConfig.FINISHERS.set(true);
            second.setCustomName(Component.literal("Bob"));
            expect.accept("never one with a name", !Finishers.tryFinish(player, second.getId()));
            second.setCustomName(null);
            second.setPos(home.add(7.0, 0.0, 0.0));
            expect.accept("not from seven blocks with a sword", !Finishers.tryFinish(player, second.getId()));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.HEARTWOOD_OF_PALLAS.get()));
            second.setHealth(1.0f);
            expect.accept("but a bow reaches it there, and without looking", Finishers.tryFinish(player, second.getId()) && state.hold.style == FinishStyle.WITHOUT_LOOKING);
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            tick(player, 5);
            player.hurt(level.damageSources().generic(), player.getMaxHealth() * 0.10f);
            expect.accept("a small blow does not break the hold", state.hold != null);
            player.invulnerableTime = 0;
            player.hurt(level.damageSources().generic(), player.getMaxHealth() * 0.40f);
            expect.accept("a hard one does, and the mob is free", state.hold == null && second.isAlive() && second.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0
                    && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed);
            second.discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.VEIGOS_BLADE.get()));

            state.readyAt = 0;
            Mob third = weak(level, player, EntityType.HUSK, near);
            expect.accept("a husk as weak as that can be finished", Finishers.tryFinish(player, third.getId()));
            tick(player, 4);
            player.setHealth(player.getMaxHealth() * 0.5f);
            float held = player.getHealth();
            third.kill();
            tick(player, 2);
            expect.accept("if somebody else kills it, the player is let go with nothing", state.hold == null && player.getHealth() == held);

            for (EntityType<? extends Mob> never : java.util.List.of(EntityType.WARDEN, EntityType.VILLAGER, EntityType.COW, EntityType.IRON_GOLEM, EntityType.GHAST)) {
                state.readyAt = 0;
                Mob mob = weak(level, player, never, near);
                expect.accept("never a " + EntityType.getKey(never).getPath(), !Finishers.tryFinish(player, mob.getId()));
                mob.discard();
            }
            for (var weapon : java.util.Map.of(FinishStyle.HEADSMAN, "ascension_combat:darius_axe", FinishStyle.NAIL, "minecraft:mace", FinishStyle.PINNED, "ascension_combat:spear_of_shojin",
                    FinishStyle.THREE_STEPS, "ascension_combat:endless_hunger", FinishStyle.UNMAKE, "ascension_combat:darken_blade").entrySet()) {
                FinishStyle style = weapon.getKey();
                state.readyAt = 0;
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(weapon.getValue()))));
                Mob mob = weak(level, player, EntityType.HUSK, near);
                boolean began = Finishers.tryFinish(player, mob.getId()) && state.hold.style == style;
                tick(player, style.kill - 1);
                boolean lived = mob.isAlive();
                tick(player, 1);
                boolean died = mob.isDeadOrDying();
                tick(player, style.length);
                expect.accept(style.id() + " with " + weapon.getValue() + ": begins, kills in its tick and not before, and lets go",
                        began && lived && died && state.hold == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed);
            }
            state.readyAt = 0;
            Mob spider = weak(level, player, EntityType.SPIDER, near);
            Mob rider = weak(level, player, EntityType.SKELETON, near);
            rider.startRiding(spider, true);
            expect.accept("never a rider, nor what it rides", !Finishers.tryFinish(player, rider.getId()) && !Finishers.tryFinish(player, spider.getId()));
            rider.discard();
            spider.discard();
        } finally {
            if (state.hold != null) {
                state.hold = null;
            }
            state.readyAt = 0;
            UltimateConfig.FINISHERS.set(before);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setHealth(player.getMaxHealth());
            player.teleportTo(came.x, came.y, came.z);
        }
    }

    /** Whoever this is may finish again at once: for the films. */
    public static void rested(ServerPlayer player) {
        player.getData(FinisherContent.STATE.get()).readyAt = 0;
    }

    private static Mob weak(ServerLevel level, ServerPlayer player, EntityType<? extends Mob> type, Vec3 at) {
        // Less than what an unarmed hand takes off somebody in armour: the stand-in's weapons give it nothing until the game has ticked it.
        Mob mob = spawn(level, type, at);
        mob.setHealth(0.4f);
        return mob;
    }

    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void tick(ServerPlayer player, int times) {
        for (int i = 0; i < times; i++) {
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        }
    }
}
