package com.ascension.combat.internal.ultimate;

import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.rune.RuneConfig;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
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
            int reached = com.ascension.combat.api.growth.GrowthProgress.milestonesReached(player);     // the world remembers the bosses an earlier run of this killed
            expect.accept("locked before the fifth milestone and open from it (this one has " + reached + ")",
                    "locked".equals(Ultimates.refusal(player)) == reached < UltimateRules.MILESTONE);
            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            boolean path = player.getData(CombatAttachments.RUNE_PAGE).page().primary().isPresent();
            expect.accept(path ? "ready with a path and a weapon" : "no rune path, no ultimate", path ? Ultimates.refusal(player) == null : "no_path".equals(Ultimates.refusal(player)));

            // A boss, with all it wears and sixteen blocks off: the whole number, then half, then a quarter.
            Mob boss = spawn(level, EntityType.WARDEN, home.add(3, 0, 0));
            zombie.discard();
            float all = worth(player, UltimateMove.LAST_WORD);
            expect.accept("Last Word is worth twelve times the attack (" + all + ")", near(all, (float) (12.0 * player.getAttributeValue(Attributes.ATTACK_DAMAGE))));
            for (float share : new float[] {1.0f, 0.5f, 0.25f}) {
                float lost = cost(player, state, UltimateMove.LAST_WORD, boss);
                expect.accept("Last Word takes " + share + " of it off a boss (" + lost + " of " + all + ")", near(lost, all * share));
            }
            boss.removeData(UltimateContent.CROWD.get());
            float sky = cost(player, state, UltimateMove.FALLING_SKY, boss);
            float splinters = worth(player, UltimateMove.FALLING_SKY);
            expect.accept("Falling Sky's eight splinters make one ultimate (" + sky + " of " + splinters + ")", near(sky, splinters));
            for (var weapon : List.of(CombatContent.VEIGOS_BLADE, CombatContent.SPEAR_OF_SHOJIN, CombatContent.RAGEFANG, CombatContent.DARKEN_BLADE, CombatContent.DIVINE_SUNDERER,
                    CombatContent.WRAITHBLADE, CombatContent.ENDLESS_HUNGER, CombatContent.HEARTWOOD_OF_PALLAS, CombatContent.GALEFORCE, CombatContent.MORTAL_REMINDER)) {
                boss.removeData(UltimateContent.CROWD.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon.get()));
                float with = cost(player, state, UltimateMove.FALLING_SKY, boss);
                expect.accept("and no more with " + weapon.get() + " in hand (" + with + ")", near(with, worth(player, UltimateMove.FALLING_SKY)));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.DARIUS_AXE.get()));
            boss.removeData(UltimateContent.CROWD.get());
            float ring = cost(player, state, UltimateMove.HOLD_HERE, boss);
            expect.accept("Hold Here deals its own number (" + ring + ")", near(ring, worth(player, UltimateMove.HOLD_HERE)));
            boss.removeData(UltimateContent.CROWD.get());
            float cut = cost(player, state, UltimateMove.NOBODY_SAW, boss);
            expect.accept("Nobody Saw's five cuts on a lone boss make one ultimate (" + cut + ")", near(cut, worth(player, UltimateMove.NOBODY_SAW)));
            expect.accept("with nothing to stand on past it, the Reaver stays where they are", player.position().distanceTo(home) < 0.01);
            boss.discard();
            player.teleportTo(home.x, home.y, home.z);

            // A normal mob: the same number, less its Magic Resist, or whatever it had.
            Mob husk = spawn(level, EntityType.HUSK, home.add(2, 0, 0));
            defenceless(husk);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            float mob = cost(player, state, UltimateMove.LAST_WORD, husk);
            expect.accept("a normal mob takes the same number (" + mob + ")", near(mob, all));
            husk.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(100.0);
            float resisted = cost(player, state, UltimateMove.LAST_WORD, husk);
            expect.accept("and half of it with 100 Magic Resist (" + resisted + ")", near(resisted, all / 2));
            husk.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(0.0);

            // Healing from what they deal: from what was there to take, not from the whole number.
            var omnivamp = player.getAttribute(CombatAttributes.OMNIVAMP);
            double stole = omnivamp.getBaseValue();
            omnivamp.setBaseValue(0.5);
            Mob weak = spawn(level, EntityType.HUSK, home.add(2, 0, 0));
            husk.setPos(home.add(40.0, 0.0, 0.0));
            weak.setHealth(4.0f);
            player.setHealth(1.0f);
            Ultimates.begin(player, UltimateMove.LAST_WORD);
            tick(player, UltimateMove.LAST_WORD.length + 1);
            expect.accept("half stolen back from a husk with 4 health is 2 (" + (player.getHealth() - 1.0f) + ")", !weak.isAlive() && near(player.getHealth() - 1.0f, 2.0f));
            omnivamp.setBaseValue(stole);
            player.setHealth(player.getMaxHealth());
            weak.discard();
            bosses(level, player, state, home, expect);
            husk.setPos(home.add(2.0, 0.0, 0.0));

            aiming(level, player, state, husk, home, expect);
            lastWord(level, player, state, husk, home, expect);
            nobodySaw(level, player, state, husk, home, expect);
            fallingSky(level, player, state, husk, home, expect);
            holdHere(player, state, husk, home, expect);

            // Another world, in the middle of it.
            husk.setHealth(husk.getMaxHealth());
            Ultimates.begin(player, UltimateMove.HOLD_HERE);
            tick(player, 20);
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            Mob there = spawn(nether, EntityType.HUSK, home.add(2.0, 0.0, 0.0));
            player.setServerLevel(nether);
            tick(player, 1);
            expect.accept("in another world it is broken off", state.cast == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0);
            tick(player, UltimateMove.HOLD_HERE.length);
            expect.accept("and hits nobody, there or here", there.getHealth() == there.getMaxHealth() && husk.getHealth() == husk.getMaxHealth());
            player.setServerLevel(level);
            there.discard();

            // The ring protects while it stands, and the vanished cannot be chosen.
            Ultimates.begin(player, UltimateMove.HOLD_HERE);
            var hit = new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(husk), 10.0f));
            NeoForge.EVENT_BUS.post(hit);
            expect.accept("inside the wall a blow counts a quarter (" + hit.getAmount() + ")", near(hit.getAmount(), 2.5f));
            Ultimates.begin(player, UltimateMove.NOBODY_SAW);
            husk.setTarget(player);
            expect.accept("nothing can choose the Reaver while they are gone", husk.getTarget() == null);
            Ultimates.drop(player, state);
            husk.setTarget(player);
            expect.accept("and it can again after", husk.getTarget() == player);
            husk.discard();
            expect.accept("with nobody near, nothing starts and nothing is spent", !Ultimates.begin(player, UltimateMove.NOBODY_SAW) && state.cast == null);

            state.charge = 0;
            state.rest = UltimateRules.REST;
            state.fightingUntil = Long.MAX_VALUE;
            tick(player, 100);
            expect.accept("while it rests, fighting fills nothing", state.charge == 0 && state.rest == UltimateRules.REST - 100);
            Ultimates.fill(player);
            expect.accept("the command fills it and ends its rest", state.charge == UltimateRules.FULL && state.rest == 0);
            state.rest = 40;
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

    /** Five cuts that nobody feels until they all open, and a way through that ends on solid ground and never behind a wall. */
    private static void nobodySaw(ServerLevel level, ServerPlayer player, UltimateState state, Mob husk, Vec3 home, BiConsumer<String, Boolean> expect) {
        BlockPos under = BlockPos.containing(home).below();
        BlockPos.betweenClosed(under.offset(-1, 0, -4), under.offset(14, 0, 4)).forEach(at -> level.setBlock(at, Blocks.STONE.defaultBlockState(), 2));
        Vec3 feet = new Vec3(home.x, under.getY() + 1.0, home.z);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        float blow = worth(player, UltimateMove.NOBODY_SAW);
        Mob far = spawn(level, EntityType.HUSK, feet.add(5.5, 0.0, 0.6));
        defenceless(far);
        far.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        for (boolean walled : new boolean[] {false, true}) {
            BlockPos wall = under.offset(7, 1, 0);
            BlockPos.betweenClosed(wall.offset(0, 0, -4), wall.offset(0, 3, 4)).forEach(at -> level.setBlock(at, walled ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2));
            player.teleportTo(feet.x, feet.y, feet.z);
            for (Mob mob : List.of(husk, far)) {
                mob.setHealth(mob.getMaxHealth());
                mob.setDeltaMovement(Vec3.ZERO);
                mob.invulnerableTime = 0;
            }
            husk.setPos(feet.add(3.0, 0.0, 0.0));
            far.setPos(feet.add(5.5, 0.0, 0.6));
            Ultimates.begin(player, UltimateMove.NOBODY_SAW);
            if (walled) {
                tick(player, 30);
                expect.accept("a wall behind them is a wall: the Reaver stands on this side of it, with room (" + player.position().subtract(feet) + ")",
                        player.getX() < wall.getX() && player.getX() > feet.x + 1.0 && level.noCollision(player));
                Ultimates.drop(player, state);
                continue;
            }
            expect.accept("five cuts for two, the nearer first " + state.cast.path, state.cast.path.size() == 5 && state.cast.path.get(0) == husk.getId() && state.cast.path.get(1) == far.getId());
            expect.accept("they stand still for Nobody Saw", player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0);
            var hit = new LivingIncomingDamageEvent(player, new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(husk), 10.0f));
            NeoForge.EVENT_BUS.post(hit);
            expect.accept("and a blow counts half (" + hit.getAmount() + ")", near(hit.getAmount(), 5.0f));
            tick(player, 20);
            husk.setDeltaMovement(0.4, 0.4, 0.4);
            tick(player, 1);
            expect.accept("whoever is cut stands still", husk.getDeltaMovement().length() < 0.001);
            tick(player, 19);
            Vec3 stands = player.position().subtract(feet);
            expect.accept("nothing is hurt before the cuts open", husk.getHealth() == husk.getMaxHealth() && far.getHealth() == far.getMaxHealth());
            expect.accept("the Reaver stands past the last of them, on the ground, and looks back (" + stands + ", " + player.getYRot() + ")",
                    stands.x > 7.0 && Math.abs(stands.y) < 0.1 && player.getLookAngle().x < -0.9);
            tick(player, 1);
            expect.accept("then all of them, once each (" + (husk.getMaxHealth() - husk.getHealth()) + " and " + (far.getMaxHealth() - far.getHealth()) + " of " + blow + ")",
                    near(husk.getMaxHealth() - husk.getHealth(), blow) && near(far.getMaxHealth() - far.getHealth(), blow));
            tick(player, 3);
            expect.accept("and a moment later they are thrown a little (" + husk.getDeltaMovement() + ")", husk.getDeltaMovement().y > 0.05 && husk.getDeltaMovement().y < 0.4);
            tick(player, UltimateMove.NOBODY_SAW.length);
            expect.accept("then the Reaver walks again", state.cast == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed);
        }
        far.discard();
        BlockPos.betweenClosed(under.offset(-1, 0, -4), under.offset(14, 4, 4)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
        player.teleportTo(home.x, home.y, home.z);
        husk.setHealth(husk.getMaxHealth());
        husk.setPos(home.add(2.0, 0.0, 0.0));
        husk.setDeltaMovement(Vec3.ZERO);
    }

    /** What stands under the broken sky is held until the last of it has come down, and nothing is hurt before the arms come down. */
    private static void fallingSky(ServerLevel level, ServerPlayer player, UltimateState state, Mob husk, Vec3 home, BiConsumer<String, Boolean> expect) {
        husk.setPos(home.add(6.0, 0.0, 0.0));
        husk.setHealth(husk.getMaxHealth());
        husk.setDeltaMovement(Vec3.ZERO);
        Ultimates.begin(player, UltimateMove.FALLING_SKY, at(husk.getId(), husk.position()));
        expect.accept("they do not walk while they call the sky", player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0);
        tick(player, 25);
        husk.setDeltaMovement(0.4, 0.4, 0.4);
        tick(player, 1);
        expect.accept("whoever is under it stands still", husk.getDeltaMovement().length() < 0.001);
        tick(player, 12);
        expect.accept("nothing is hurt before the first splinter", husk.getHealth() == husk.getMaxHealth());
        float blow = worth(player, UltimateMove.FALLING_SKY);
        tick(player, 15);
        float some = husk.getMaxHealth() - husk.getHealth();
        expect.accept("seven of them do less than two thirds of it (" + some + " of " + blow + ")", near(some, blow * 0.63f));
        tick(player, 2);
        expect.accept("and the last the rest", near(husk.getMaxHealth() - husk.getHealth(), blow));
        tick(player, UltimateMove.FALLING_SKY.length);
        expect.accept("then they walk again", state.cast == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0);
        husk.setHealth(husk.getMaxHealth());
        husk.setPos(home.add(2.0, 0.0, 0.0));
        husk.setDeltaMovement(Vec3.ZERO);
    }

    /** The wall puts out who is in it, and falls upon who stands before it. */
    private static void holdHere(ServerPlayer player, UltimateState state, Mob husk, Vec3 home, BiConsumer<String, Boolean> expect) {
        husk.setHealth(husk.getMaxHealth());
        husk.setPos(home.add(2.0, 0.0, 0.0));
        husk.setDeltaMovement(Vec3.ZERO);
        Ultimates.begin(player, UltimateMove.HOLD_HERE);
        expect.accept("they stand still for Hold Here", player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0);
        tick(player, 13);
        expect.accept("whoever is inside the wall is put out (" + husk.getDeltaMovement() + ")", husk.getDeltaMovement().x > 0.2);
        husk.setPos(home.add(7.5, 0.0, 0.0));
        husk.setDeltaMovement(Vec3.ZERO);
        tick(player, 58);
        expect.accept("whoever stands before it is let be until it falls", husk.getHealth() == husk.getMaxHealth() && husk.getDeltaMovement().length() < 0.001);
        tick(player, 1);
        float blow = worth(player, UltimateMove.HOLD_HERE);
        expect.accept("and then it falls upon them (" + (husk.getMaxHealth() - husk.getHealth()) + " of " + blow + ")", near(husk.getMaxHealth() - husk.getHealth(), blow));
        tick(player, UltimateMove.HOLD_HERE.length);
        expect.accept("then they walk again", state.cast == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0);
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

    /** The stats an early and a late set have, by {@code tools/setups.py}: the ones each ultimate is worked out from. */
    private static final Map<UltimateMove, UltimateRules.Stats[]> SETS = Map.of(
            UltimateMove.LAST_WORD, new UltimateRules.Stats[] {new UltimateRules.Stats(13.0, 3.0, 0.0, 20.0, 69.0), new UltimateRules.Stats(63.5, 15.0, 0.0, 140.0, 74.0)},
            UltimateMove.NOBODY_SAW, new UltimateRules.Stats[] {new UltimateRules.Stats(13.0, 3.0, 0.0, 20.0, 69.0), new UltimateRules.Stats(60.8, 81.0, 4.5, 113.0, 69.0)},
            UltimateMove.FALLING_SKY, new UltimateRules.Stats[] {new UltimateRules.Stats(12.0, 0.0, 13.0, 20.0, 69.0), new UltimateRules.Stats(42.5, 15.0, 55.0, 121.0, 84.0)},
            UltimateMove.HOLD_HERE, new UltimateRules.Stats[] {new UltimateRules.Stats(7.0, 0.0, 0.0, 32.0, 84.0), new UltimateRules.Stats(65.9, 3.0, 0.0, 194.0, 154.0)});
    /** As far off as one may be laid. Two of them take nothing at all from there, by their own kind's rule. */
    private static final double FAR = UltimateMove.SIGHT;

    /** Every ultimate takes exactly its number off every boss, whatever that boss wears and from however far away. */
    private static void bosses(ServerLevel level, ServerPlayer player, UltimateState state, Vec3 home, BiConsumer<String, Boolean> expect) {
        List<Holder<Attribute>> stats = List.of(Attributes.ATTACK_DAMAGE, CombatAttributes.LETHALITY, CombatAttributes.MAGIC_POWER, Attributes.MAX_HEALTH, CombatAttributes.ARMOR);
        double[] own = stats.stream().mapToDouble(stat -> player.getAttribute(stat).getBaseValue()).toArray();
        for (String name : List.of("minecraft:warden", "cataclysm:ignis", "cataclysm:ender_guardian", "cataclysm:netherite_monstrosity", "minecraft:wither", "minecraft:ender_dragon")) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(name)).orElse(null);
            if (type == null || !(type.create(level) instanceof Mob boss)) {
                expect.accept(name + " is here to be hit", !ModList.get().isLoaded("cataclysm"));
                continue;
            }
            boss.setNoAi(true);
            level.addFreshEntity(boss);
            double near = 2.0 + boss.getBbWidth() / 2.0;
            for (UltimateMove move : UltimateMove.values()) {
                Vec3 at = home.add(move.isPlaced() ? FAR : near, 0.0, 0.0);
                StringBuilder took = new StringBuilder();
                boolean exact = true;
                for (UltimateRules.Stats set : SETS.get(move)) {
                    double[] wanted = {set.attackDamage(), set.lethality(), set.magicPower(), set.maxHealth(), set.armor()};
                    for (int i = 0; i < wanted.length; i++) {
                        var stat = player.getAttribute(stats.get(i));
                        stat.setBaseValue(stat.getBaseValue() + wanted[i] - stat.getValue());
                    }
                    boss.setPos(at);
                    boss.removeData(UltimateContent.CROWD.get());
                    boss.setHealth(boss.getMaxHealth());
                    player.teleportTo(home.x, home.y, home.z);
                    Ultimates.begin(player, move, move.isPlaced() ? at(boss.getId(), boss.position()) : UseUltimatePayload.AT_ONCE);
                    tick(player, move.length + 1);
                    float lost = boss.getMaxHealth() - boss.getHealth();
                    float whole = UltimateRules.damage(move, set);
                    exact &= Math.abs(lost - whole) < 0.05f;
                    took.append(took.isEmpty() ? "" : ", then ").append(lost).append(" of ").append(whole);
                }
                expect.accept(name + " (" + Math.round(boss.getMaxHealth()) + ") loses all of " + move.getSerializedName() + ", " + Math.round(home.distanceTo(at)) + " blocks off, early and late: "
                        + took, exact);
            }
            // From as far off, the last blow is still the player's: their kill, their loot.
            boss.setPos(home.add(FAR, 0.0, 0.0));
            boss.removeData(UltimateContent.CROWD.get());
            boss.setHealth(5.0f);
            Ultimates.begin(player, UltimateMove.LAST_WORD, at(boss.getId(), boss.position()));
            tick(player, UltimateMove.LAST_WORD.length + 1);
            // The Dragon stops at 1 and dies in her own time.
            expect.accept(name + " killed from as far is the player's (" + boss.getHealth() + ", " + boss.getKillCredit() + ")", boss.getHealth() <= 1.0f && boss.getKillCredit() == player);
            boss.discard();
        }
        for (int i = 0; i < own.length; i++) {
            player.getAttribute(stats.get(i)).setBaseValue(own[i]);
        }

        // The same with things in the hand.
        float[] swords = new float[2];
        for (int i = 0; i < 2; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, i == 0 ? new ItemStack(Items.IRON_SWORD) : new ItemStack(CombatContent.DARIUS_AXE.get()));
            player.doTick();
            swords[i] = worth(player, UltimateMove.LAST_WORD);
        }
        player.teleportTo(home.x, home.y, home.z);
        player.setDeltaMovement(Vec3.ZERO);
        state.cast = null;
        expect.accept("a better weapon in the hand makes a harder Last Word (" + swords[0] + ", then " + swords[1] + ")", swords[1] > swords[0] * 1.2f);
    }

    private static float worth(ServerPlayer player, UltimateMove move) {
        return UltimateRules.damage(move, UltimateRules.Stats.of(player));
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
