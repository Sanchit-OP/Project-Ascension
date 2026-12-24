package com.ascension.combat.internal.ultimate;

import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.rune.RuneConfig;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The ultimates' rules on a real server, with a stand-in player, for {@code DamageChecks}. Told what to report through {@code expect}: a line, and whether it holds. */
public final class UltimateChecks {

    private UltimateChecks() {
    }

    public static void run(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        boolean before = UltimateConfig.ENABLED.get();
        var unlocks = RuneConfig.INSTANCE.unlocks.get();
        UltimateState state = player.getData(UltimateContent.STATE.get());
        // High in the open air: who can be aimed at must not hang on what stands where the stand-in happened to log in.
        Vec3 came = player.position();
        player.teleportTo(came.x, 260.0, came.z);
        Vec3 home = player.position();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.DARIUS_AXE.get()));
        try {
            state.charge = 0; // the checks before this one were a fight
            state.rest = 0;
            UltimateConfig.ENABLED.set(false);
            state.fightingUntil = Long.MAX_VALUE;
            tick(player, 20);
            expect.accept("switched off: fighting charges nothing", state.charge == 0);
            UltimateConfig.ENABLED.set(true);

            state.fightingUntil = 0;
            tick(player, 20);
            expect.accept("nothing charges out of a fight", state.charge == 0);
            Mob zombie = spawn(level, EntityType.ZOMBIE, home.add(2, 0, 0));
            player.invulnerableTime = 0;
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().fall(), 1.0f)));
            expect.accept("a fall is no fight", state.fightingUntil == 0);
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(zombie), 1.0f)));
            expect.accept("a zombie's blow is a fight", state.fightingUntil > level.getGameTime());
            tick(player, UltimateRules.FULL - 1);
            expect.accept("not full a tick before 80 seconds", state.charge == UltimateRules.FULL - 1);
            tick(player, 5);
            expect.accept("full after 80 seconds, and no fuller", state.charge == UltimateRules.FULL);

            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.PROGRESSIVE);
            expect.accept("locked before the fifth milestone", "locked".equals(Ultimates.refusal(player)));
            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            boolean path = player.getData(CombatAttachments.RUNE_PAGE).page().primary().isPresent();
            expect.accept(path ? "ready with a path and a weapon" : "no rune path, no ultimate", path ? Ultimates.refusal(player) == null : "no_path".equals(Ultimates.refusal(player)));

            // A boss with no Magic Resist: eight hundredths, then half, then a quarter.
            Mob boss = spawn(level, EntityType.WARDEN, home.add(3, 0, 0));
            zombie.discard();
            defenceless(boss);
            float all = boss.getMaxHealth() * UltimateRules.OF_A_BOSS;
            for (float share : new float[] {1.0f, 0.5f, 0.25f}) {
                float lost = cost(player, state, UltimateMove.LAST_WORD, boss);
                expect.accept("Last Word takes " + share + " of 8% off a boss (" + lost + " of " + all + ")", near(lost, all * share));
            }
            boss.removeData(UltimateContent.CROWD.get());
            float sky = cost(player, state, UltimateMove.FALLING_SKY, boss);
            expect.accept("Falling Sky's eight lights make one ultimate (" + sky + ")", near(sky, all));
            for (var weapon : List.of(CombatContent.VEIGOS_BLADE, CombatContent.SPEAR_OF_SHOJIN, CombatContent.RAGEFANG, CombatContent.DARKEN_BLADE, CombatContent.DIVINE_SUNDERER,
                    CombatContent.WRAITHBLADE, CombatContent.ENDLESS_HUNGER, CombatContent.HEARTWOOD_OF_PALLAS, CombatContent.GALEFORCE, CombatContent.MORTAL_REMINDER)) {
                boss.removeData(UltimateContent.CROWD.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon.get()));
                float with = cost(player, state, UltimateMove.FALLING_SKY, boss);
                expect.accept("and no more with " + weapon.get() + " in hand (" + with + ")", near(with, all));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.DARIUS_AXE.get()));
            boss.removeData(UltimateContent.CROWD.get());
            float ring = cost(player, state, UltimateMove.HOLD_HERE, boss);
            expect.accept("Hold Here deals half (" + ring + ")", near(ring, all / 2));
            boss.removeData(UltimateContent.CROWD.get());
            float cut = cost(player, state, UltimateMove.NOBODY_SAW, boss);
            expect.accept("Nobody Saw's five cuts on a lone boss make one ultimate (" + cut + ")", near(cut, all));
            expect.accept("and the Reaver steps out within reach of it", player.distanceTo(boss) < 4.0f);
            boss.discard();
            player.teleportTo(home.x, home.y, home.z);

            // A normal mob: five times the attack, or whatever it had.
            Mob husk = spawn(level, EntityType.HUSK, home.add(2, 0, 0));
            defenceless(husk);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            float mob = cost(player, state, UltimateMove.LAST_WORD, husk);
            expect.accept("a normal mob takes five times the attack (" + mob + ")", near(mob, (float) (5.0 * player.getAttributeValue(Attributes.ATTACK_DAMAGE))));

            aiming(level, player, state, husk, home, expect);
            lastWord(level, player, state, husk, home, expect);

            // The ring protects while it stands, and the vanished cannot be chosen.
            Ultimates.begin(player, UltimateMove.HOLD_HERE);
            var hit = new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(husk), 10.0f));
            NeoForge.EVENT_BUS.post(hit);
            expect.accept("inside the ring a blow counts half (" + hit.getAmount() + ")", near(hit.getAmount(), 5.0f));
            Ultimates.begin(player, UltimateMove.NOBODY_SAW);
            husk.setTarget(player);
            expect.accept("nothing can choose the Reaver while they are gone", husk.getTarget() == null);
            state.cast = null;
            husk.setTarget(player);
            expect.accept("and it can again after", husk.getTarget() == player);
            husk.discard();
            expect.accept("with nobody near, nothing starts and nothing is spent", !Ultimates.begin(player, UltimateMove.NOBODY_SAW) && state.cast == null);

            state.charge = 0;
            state.rest = UltimateRules.REST;
            state.fightingUntil = Long.MAX_VALUE;
            tick(player, 100);
            expect.accept("while it rests, fighting fills nothing", state.charge == 0 && state.rest == UltimateRules.REST - 100);
            state.charge = 1001;
            var saved = UltimateState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, state).getOrThrow();
            UltimateState back = UltimateState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow();
            expect.accept("charge and rest are saved", back.charge == state.charge && back.rest == state.rest);
        } finally {
            state.charge = 0;
            state.rest = 0;
            state.fightingUntil = 0;
            state.cast = null;
            UltimateConfig.ENABLED.set(before);
            RuneConfig.INSTANCE.unlocks.set(unlocks);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.teleportTo(came.x, came.y, came.z);
        }
    }

    /** Where somebody aimed is their client's word: the server takes it only if it could be so. */
    private static void aiming(ServerLevel level, ServerPlayer player, UltimateState state, Mob husk, Vec3 home, BiConsumer<String, Boolean> expect) {
        Vec3 there = home.add(9.0, 0.0, 0.0);
        husk.setPos(there);
        expect.accept("aimed at a place with a foe on it: it starts, there", Ultimates.begin(player, UltimateMove.LAST_WORD, at(-1, there.add(1.5, 0.0, 0.0)))
                && near((float) state.cast.centre.x, (float) there.x + 1.5f));
        husk.setPos(there.add(0.0, 0.0, 2.0));
        tick(player, 1);
        expect.accept("and goes along with that one when it walks", near((float) state.cast.centre.x, (float) there.x + 1.5f) && near((float) (state.cast.centre.z - there.z), 2.0f));
        husk.setPos(there);
        Ultimates.drop(player, state);
        expect.accept("aimed at a foe: it follows that one", Ultimates.begin(player, UltimateMove.LAST_WORD, at(husk.getId(), there)) && state.cast.target == husk.getId());
        Ultimates.drop(player, state);
        expect.accept("aimed where nobody stands: nothing", !Ultimates.begin(player, UltimateMove.LAST_WORD, at(-1, home.add(-9.0, 0.0, 0.0))));
        husk.setPos(home.add(31.0, 0.0, 0.0));
        expect.accept("aimed further than anybody can: nothing", !Ultimates.begin(player, UltimateMove.LAST_WORD, at(husk.getId(), husk.position()))
                && !Ultimates.begin(player, UltimateMove.LAST_WORD, at(-1, husk.position())));
        expect.accept("a place that is no place: nothing", !Ultimates.begin(player, UltimateMove.LAST_WORD, at(-1, new Vec3(Double.NaN, 0.0, Double.POSITIVE_INFINITY))));
        husk.setPos(there);
        BlockPos wall = BlockPos.containing(home.add(5.0, 0.0, 0.0));
        BlockPos.betweenClosed(wall.offset(0, -2, -3), wall.offset(0, 4, 3)).forEach(pos -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2));
        expect.accept("aimed through a wall: nothing", !Ultimates.begin(player, UltimateMove.LAST_WORD, at(husk.getId(), there)) && !Ultimates.begin(player, UltimateMove.LAST_WORD, at(-1, there)));
        BlockPos.betweenClosed(wall.offset(0, -2, -3), wall.offset(0, 4, 3)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
        Mob cow = spawn(level, EntityType.COW, home.add(-6.0, 0.0, 0.0));
        expect.accept("aimed at a cow: nothing", !Ultimates.begin(player, UltimateMove.LAST_WORD, at(cow.getId(), cow.position())));
        cow.discard();
    }

    /** Whoever drives their weapon into the ground stands over it, and what stood on the mark is held and then thrown. */
    private static void lastWord(ServerLevel level, ServerPlayer player, UltimateState state, Mob husk, Vec3 home, BiConsumer<String, Boolean> expect) {
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        husk.setPos(home.add(6.0, 0.0, 0.0));
        husk.setHealth(husk.getMaxHealth());
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        Mob giant = spawn(level, EntityType.WARDEN, home.add(6.0, 0.0, 1.5));
        Ultimates.begin(player, UltimateMove.LAST_WORD, at(husk.getId(), husk.position()));
        expect.accept("they stand still for Last Word", player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0);
        var hit = new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(husk), 10.0f));
        NeoForge.EVENT_BUS.post(hit);
        expect.accept("a blow counts half while they hold on to it (" + hit.getAmount() + ")", near(hit.getAmount(), 5.0f));
        player.setDeltaMovement(Vec3.ZERO);
        player.knockback(1.0, 1.0, 0.0);
        expect.accept("and nothing pushes them", player.getDeltaMovement().horizontalDistance() < 0.001);
        tick(player, 20);
        husk.setDeltaMovement(0.4, 0.4, 0.4);
        tick(player, 1);
        expect.accept("what stands on the mark is held there", husk.getDeltaMovement().length() < 0.001);
        tick(player, 9);
        expect.accept("nothing is hurt a tick before it lands", husk.getHealth() == husk.getMaxHealth());
        tick(player, 1);
        expect.accept("and then it is", husk.getHealth() < husk.getMaxHealth() && husk.getDeltaMovement().length() < 0.001);
        tick(player, 3);
        expect.accept("a moment later it is thrown (" + husk.getDeltaMovement() + ")", husk.getDeltaMovement().y > 0.3);
        expect.accept("a boss is not", giant.getDeltaMovement().y <= 0.0);
        tick(player, UltimateMove.LAST_WORD.length);
        expect.accept("then they walk again", state.cast == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed);
        giant.discard();

        var page = player.getData(CombatAttachments.RUNE_PAGE);
        var worn = page.page();
        page.set(new com.ascension.combat.internal.rune.RunePage(java.util.Optional.of(com.ascension.combat.api.rune.RunePath.VANGUARD), java.util.Optional.empty(), List.of(),
                java.util.Optional.empty(), List.of(), List.of()));
        state.charge = UltimateRules.FULL;
        state.rest = 0;
        player.setOnGround(false);
        Ultimates.tryUse(player, UseUltimatePayload.AT_ONCE);
        expect.accept("in the air there is no ground to drive it into, and nothing is spent", state.cast == null && state.charge == UltimateRules.FULL);
        player.setOnGround(true);
        Ultimates.tryUse(player, at(-1, home.add(-9.0, 0.0, 0.0)));
        expect.accept("nor is it by aiming at nobody", state.cast == null && state.charge == UltimateRules.FULL && state.rest == 0);
        Ultimates.tryUse(player, UseUltimatePayload.AT_ONCE);
        expect.accept("a tap finds the foe by itself, and spends it", state.cast != null && state.cast.target == husk.getId() && state.charge == 0 && state.rest == UltimateRules.REST);
        tick(player, UltimateMove.LAST_WORD.length + 1);
        page.set(worn);
        state.rest = 0;
        husk.setHealth(husk.getMaxHealth());
        husk.setPos(home.add(2.0, 0.0, 0.0));
        husk.setDeltaMovement(Vec3.ZERO);
    }

    private static UseUltimatePayload at(int target, Vec3 spot) {
        return new UseUltimatePayload(target, java.util.Optional.of(spot));
    }

    /** For the films: turned on, this full, still resting this long, and in a fight for the next minute. */
    public static void open(ServerPlayer player, int charge, int rest) {
        UltimateConfig.ENABLED.set(true);
        UltimateState state = player.getData(UltimateContent.STATE.get());
        state.charge = charge;
        state.rest = rest;
        state.fightingUntil = player.level().getGameTime() + 1200;
        state.cast = null;
    }

    /** Uses one move to its end and says what it cost the target. */
    private static float cost(ServerPlayer player, UltimateState state, UltimateMove move, LivingEntity target) {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        Ultimates.begin(player, move);
        tick(player, move.length + 1);
        return target.getMaxHealth() - target.getHealth();
    }

    private static void tick(ServerPlayer player, int times) {
        for (int i = 0; i < times; i++) {
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        }
    }

    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, Vec3 at) {
        T mob = type.create(level);
        mob.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
        mob.setNoAi(true);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void defenceless(LivingEntity target) {
        var resist = target.getAttribute(CombatAttributes.MAGIC_RESIST);
        if (resist != null) {
            resist.getModifiers().forEach(modifier -> resist.removeModifier(modifier.id()));
            resist.setBaseValue(0.0);
        }
    }

    private static boolean near(float value, float wanted) {
        return Math.abs(value - wanted) <= Math.max(0.05f, wanted * 0.02f);
    }
}
