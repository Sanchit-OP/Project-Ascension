package com.ascension.combat.internal.rune;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.growth.GrowthAttachments;
import com.ascension.combat.internal.growth.GrowthState;
import com.ascension.combat.internal.growth.PlayerGrowth;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.net.StarCallPayload;
import com.ascension.combat.internal.rune.vanguard.NotYetEffects;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The runes of docs/progression/power-rework.md on a real server, for {@code DamageChecks}, which calls {@link #tick} once a tick until it says it is done:
 * what each does to a real target, and that what it changed is as it was once its time is over.
 */
public final class RuneChecks {

    private static final float HEALTH = 6000.0f;
    private static final ResourceLocation CHECKS = Runes.id("rune_checks");

    private static int now = -1;
    private static Vec3 came;
    private static final List<Mob> ALL = new ArrayList<>();
    private static Mob mob;
    private static Mob slowed;
    private static Mob unwoven;
    private static Mob burns;
    private static Mob burnsMore;
    private static Mob strong;
    private static final List<Mob> UNDER_THE_STAR = new ArrayList<>();
    private static final List<Float> starHealth = new ArrayList<>();
    private static double walk;
    private static double pace;
    private static float whole;
    private static float owed;
    private static float healthThen;
    private static float burnsThen;
    private static float burnsMoreThen;

    private RuneChecks() {
    }

    /** @return true once there is nothing left to wait for */
    public static boolean tick(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect, Supplier<List<StarCallPayload>> stars) {
        now++;
        if (now == 0) {
            begin(level, player, expect);
            return false;
        }
        player.getFoodData().setFoodLevel(10); // nobody heals of a full stomach while a debt is being paid
        player.getFoodData().setSaturation(0.0f);
        player.doTick();
        if (now % 20 == 5) {
            hit(player, strong);
        }
        if (now == 20) {
            expect.accept("Heavy Sky still slows after a second", near(slowed.getAttributeValue(Attributes.MOVEMENT_SPEED), pace * 0.7));
        }
        if (now == 35) {
            expect.accept("and is gone after one and a half", near(slowed.getAttributeValue(Attributes.MOVEMENT_SPEED), pace));
        }
        if (now == 45) {
            expect.accept("Momentum is gone after two seconds without a hit: speed (" + player.getAttributeValue(Attributes.MOVEMENT_SPEED) + " of " + walk + ")",
                    near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), walk));
            expect.accept("and the push", near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0)
                    && near(player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 0.0));
        }
        if (now == 70) {
            float lost = burnsThen - burns.getHealth();
            // Its beats are magic, so the rune's own growth, up to a tenth, is on them as well.
            expect.accept("Slow Burn takes 1% of its health over three seconds, and what the fight adds (" + lost + ", from 60 to 66)", lost > 59.9f && lost < 66.1f);
            lost = burnsMoreThen - burnsMore.getHealth();
            expect.accept("and 2% with 50 Magic Power (" + lost + ", from 120 to 132)", lost > 119.9f && lost < 132.1f);
        }
        if (now == 95) {
            float lost = healthThen - player.getHealth();
            expect.accept("Not Yet: what was owed is paid over four seconds, and no more, even where mobs hit twice as hard (" + lost + " of " + owed + ")", near(lost, owed));
            com.ascension.combat.internal.mobs.MobConfig.INSTANCE.mobDamage.set(1.0);
            expect.accept("and nothing is left", LingeringDamage.left(player, NotYetEffects.OWED) == 0.0f);
        }
        if (now == 110) {
            expect.accept("Unweave gives the Magic Resist back after five seconds", near(unwoven.getAttributeValue(CombatAttributes.MAGIC_RESIST), 50.0));
        }
        if (now < 130) {
            return false;
        }
        if (now == 130) {
            float grown = magic(level, player, mob, 100.0f);
            int seconds = player.getData(RuneAttachments.SLOW_BURN).stacks();
            page(player, null, null, null);
            float plain = magic(level, player, mob, 100.0f);
            expect.accept("Slow Burn: after " + seconds + " seconds of fighting magic is 10% stronger (" + grown + " over " + plain + ")", near(grown, plain * 1.1));
            player.doTick();
            expect.accept("and the growth ends with the rune", player.getData(RuneAttachments.SLOW_BURN).stacks() == 0);
            pointsBack(player, expect);
            callStar(level, player, stars);
        }
        if (now < 153) {
            return false;
        }
        try {
            landed(expect, stars.get());
        } finally {
            com.ascension.combat.internal.mobs.MobConfig.INSTANCE.mobDamage.set(1.0);
            ALL.forEach(Mob::discard);
            page(player, null, null, null);
            player.getAttribute(Attributes.MAX_HEALTH).removeModifier(CHECKS);
            player.getAttribute(Attributes.ATTACK_SPEED).removeModifier(CHECKS);
            player.getAttribute(CombatAttributes.MAGIC_POWER).removeModifier(CHECKS);
            player.setHealth(player.getMaxHealth());
            player.teleportTo(came.x, came.y, came.z);
        }
        return true;
    }

    private static void begin(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        came = player.position();
        player.teleportTo(came.x, 260.0, came.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        page(player, null, null, null);
        give(player, Attributes.MAX_HEALTH, 200.0);
        give(player, Attributes.ATTACK_SPEED, 1000.0); // every blow is a full one
        player.setHealth(player.getMaxHealth());
        player.setAbsorptionAmount(0.0f);
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(0.0f);
        mob = husk(level, player, 0, 0.0);
        slowed = husk(level, player, 1, 0.0);
        unwoven = husk(level, player, 2, 50.0);
        burns = husk(level, player, 3, 0.0);
        burnsMore = husk(level, player, 4, 0.0);
        strong = husk(level, player, 5, 0.0);

        // Heavy Sky
        pace = slowed.getAttributeValue(Attributes.MOVEMENT_SPEED);
        page(player, RunePath.AETHERWRIGHT, null, "heavy_sky");
        magic(level, player, slowed, 5.0f);
        expect.accept("Heavy Sky: magic makes its target 30% slower", near(slowed.getAttributeValue(Attributes.MOVEMENT_SPEED), pace * 0.7));
        magic(level, player, slowed, 5.0f);
        expect.accept("and a second hit no slower than that", near(slowed.getAttributeValue(Attributes.MOVEMENT_SPEED), pace * 0.7));

        // Unweave
        page(player, RunePath.AETHERWRIGHT, null, "unweave");
        float first = magic(level, player, unwoven, 100.0f);
        expect.accept("Unweave: the first magic hit meets all of its Magic Resist and takes 3 off", near(first, 100.0 * Math.pow(0.5, 0.5))
                && near(unwoven.getAttributeValue(CombatAttributes.MAGIC_RESIST), 47.0));
        for (int i = 0; i < 14; i++) {
            magic(level, player, unwoven, 5.0f);
        }
        expect.accept("fifteen hits take 30 and no more (" + unwoven.getAttributeValue(CombatAttributes.MAGIC_RESIST) + ")",
                near(unwoven.getAttributeValue(CombatAttributes.MAGIC_RESIST), 20.0));

        // Momentum
        walk = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        page(player, RunePath.VANGUARD, null, "momentum");
        player.getData(RuneAttachments.MOMENTUM).clear();
        hit(player, mob);
        expect.accept("Momentum: a hit makes you 3% faster", near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), walk * 1.03));
        expect.accept("and can still be pushed", near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0));
        for (int i = 0; i < 6; i++) {
            hit(player, mob);
        }
        expect.accept("seven make it 15%, not more (" + player.getAttributeValue(Attributes.MOVEMENT_SPEED) / walk + ")",
                near(player.getAttributeValue(Attributes.MOVEMENT_SPEED), walk * 1.15));
        expect.accept("and nothing pushes you", near(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 1.0)
                && near(player.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE), 1.0));

        // Gathering Charge
        page(player, RunePath.AETHERWRIGHT, null, "gathering_charge");
        double before = player.getAttributeValue(CombatAttributes.MAGIC_POWER);
        for (EntityType<? extends Mob> type : List.of(EntityType.STRAY, EntityType.STRAY, EntityType.CAVE_SPIDER)) {
            Mob victim = type.create(level);
            victim.moveTo(player.getX(), player.getY(), player.getZ() + 2.0);
            level.addFreshEntity(victim);
            victim.hurt(level.damageSources().playerAttack(player), 100000.0f);
        }
        double grown = player.getAttributeValue(CombatAttributes.MAGIC_POWER) - before;
        expect.accept("Gathering Charge: two kinds of enemy, three deaths, 1.2 Magic Power (" + grown + ")", near(grown, 1.2));

        // Challenge
        page(player, null, null, null);
        float plain = blow(level, player, 20.0f);
        page(player, RunePath.BULWARK, null, "challenge");
        float before2 = blow(level, player, 20.0f);
        hit(player, mob);
        float softer = blow(level, player, 20.0f);
        expect.accept("Challenge: whoever you have hit hurts you 10% less (" + plain + ", " + before2 + ", " + softer + ")", near(before2, plain) && near(softer, plain * 0.9));

        // Slow Burn: one with none and one with 50 Magic Power.
        page(player, RunePath.AETHERWRIGHT, "slow_burn", null);
        hit(player, burns);
        burnsThen = burns.getHealth();
        give(player, CombatAttributes.MAGIC_POWER, 50.0 - player.getAttributeValue(CombatAttributes.MAGIC_POWER));
        hit(player, burnsMore);
        player.getAttribute(CombatAttributes.MAGIC_POWER).removeModifier(CHECKS);
        burnsMoreThen = burnsMore.getHealth();

        // Not Yet, last: from here on nothing else may touch the player's health.
        page(player, null, null, null);
        whole = blow(level, player, 60.0f);
        page(player, RunePath.VANGUARD, "not_yet", null);
        float atOnce = blow(level, player, 60.0f);
        owed = LingeringDamage.left(player, NotYetEffects.OWED);
        expect.accept("Not Yet: a third of the blow waits (" + atOnce + " now and " + owed + " owed of " + whole + ")",
                near(atOnce, whole * 0.67) && near(owed, whole * 0.33));
        hit(player, mob);
        float eased = LingeringDamage.left(player, NotYetEffects.OWED);
        expect.accept("a full hit strikes 15% of it off (" + eased + ")", near(eased, owed * 0.85));
        hit(player, slowed);
        expect.accept("and one swing through two enemies is one hit", near(LingeringDamage.left(player, NotYetEffects.OWED), eased));
        owed = eased;
        healthThen = player.getHealth();
        com.ascension.combat.internal.mobs.MobConfig.INSTANCE.mobDamage.set(2.0);    // paid in the mob's name: its share must not come on top a second time
        page(player, RunePath.AETHERWRIGHT, "slow_burn", null);
        player.getData(RuneAttachments.SLOW_BURN).clear();
        hit(player, strong);
    }

    /** Starfall: one star on one of three, the second within its reach and the third outside it. */
    private static void callStar(ServerLevel level, ServerPlayer player, Supplier<List<StarCallPayload>> stars) {
        page(player, RunePath.AETHERWRIGHT, "starfall", null);
        // Level ground of its own: on a slope they stood inside the hill, and what they lost to that was put down to the star.
        BlockPos feet = BlockPos.containing(player.getX(), player.getY(), player.getZ() + 12.0);
        BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(9, 3, 3)).forEach(at -> level.setBlock(at, at.getY() < feet.getY() ? Blocks.STONE.defaultBlockState()
                : Blocks.AIR.defaultBlockState(), 2));
        for (int i = 0; i < 3; i++) {
            Mob one = husk(level, player, 0, 0.0);
            one.moveTo(player.getX() + new double[] {0.0, 2.5, 6.0}[i], player.getY(), player.getZ() + 12.0);
            UNDER_THE_STAR.add(one);
        }
        stars.get(); // what was said before this
        hit(player, UNDER_THE_STAR.get(0));
        UNDER_THE_STAR.forEach(one -> starHealth.add(one.getHealth()));
    }

    private static void landed(BiConsumer<String, Boolean> expect, List<StarCallPayload> told) {
        expect.accept("Starfall is told once, with its place, its reach and its second " + told, told.size() == 1 && told.get(0).radius() == 3.0f && told.get(0).ticks() == 20
                && told.get(0).where().distanceTo(UNDER_THE_STAR.get(0).position()) < 0.01);
        List<Float> lost = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            lost.add(starHealth.get(i) - UNDER_THE_STAR.get(i).getHealth());
        }
        expect.accept("it takes 10 from each enemy inside its ring and nothing from the one outside " + lost,
                near(lost.get(0), 10.0) && near(lost.get(1), 10.0) && near(lost.get(2), 0.0));
    }

    /** Somebody whose nodes were taken in the web as it was before: all points back when they come in, and only that once. */
    private static void pointsBack(ServerPlayer player, BiConsumer<String, Boolean> expect) {
        PlayerGrowth.reset(player);
        int all = PlayerGrowth.pointsAvailable(player);
        player.setData(GrowthAttachments.GROWTH, GrowthState.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("[\"ascension_combat:web/r1_n\", \"ascension_combat:web/r2_n\"]")).getOrThrow());
        int less = PlayerGrowth.pointsAvailable(player);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        expect.accept("skill points spent in the old web come back at the first login (" + all + ", " + less + ", " + PlayerGrowth.pointsAvailable(player) + ")",
                less < all && PlayerGrowth.pointsAvailable(player) == all && player.getData(GrowthAttachments.GROWTH).taken().isEmpty());
        PlayerGrowth.takeAll(player, List.of(ResourceLocation.fromNamespaceAndPath("ascension_combat", "web/r1_n")));
        player.doTick();
        expect.accept("Spark gives 1.5 Magic Power (" + player.getAttributeValue(CombatAttributes.MAGIC_POWER) + ")",
                near(player.getAttributeValue(CombatAttributes.MAGIC_POWER), 1.5));
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        expect.accept("and what is taken after that stays", player.getData(GrowthAttachments.GROWTH).taken().size() == 1);
        PlayerGrowth.reset(player);
    }

    /** A blow of this much from {@link #mob}: the health it costs at once. */
    private static float blow(ServerLevel level, ServerPlayer player, float amount) {
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        float before = player.getHealth();
        player.hurt(level.damageSources().mobAttack(mob), amount);
        return before - player.getHealth();
    }

    private static void hit(ServerPlayer player, Mob target) {
        target.invulnerableTime = 0;
        player.attack(target);
    }

    private static float magic(ServerLevel level, ServerPlayer player, Mob target, float amount) {
        float before = target.getHealth();
        MagicDamage.applyStrike(target, level.damageSources().indirectMagic(player, player), amount);
        return before - target.getHealth();
    }

    private static void give(ServerPlayer player, Holder<Attribute> attribute, double amount) {
        player.getAttribute(attribute).addOrUpdateTransientModifier(new AttributeModifier(CHECKS, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void page(ServerPlayer player, RunePath path, String keystone, String minor) {
        player.getData(CombatAttachments.RUNE_PAGE).set(path == null ? RunePage.EMPTY : new RunePage(Optional.of(path),
                Optional.ofNullable(keystone).map(Runes::id), minor == null ? List.of() : List.of(Runes.id(minor)), Optional.empty(), List.of(), List.of()));
        RuneModifiers.refresh(player);
    }

    private static Mob husk(ServerLevel level, LivingEntity by, int place, double magicResist) {
        Mob husk = EntityType.HUSK.create(level);
        husk.moveTo(by.getX() + 2.0 + place * 1.5, by.getY(), by.getZ());
        husk.setNoAi(true);
        husk.setNoGravity(true);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        husk.getAttribute(Attributes.MAX_HEALTH).removeModifiers();
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        husk.setHealth(HEALTH);
        husk.getAttribute(CombatAttributes.MAGIC_RESIST).removeModifiers();
        husk.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(magicResist);
        ALL.add(husk);
        return husk;
    }

    private static boolean near(double is, double due) {
        return Math.abs(is - due) <= 0.02 + 0.002 * Math.abs(due);
    }
}
