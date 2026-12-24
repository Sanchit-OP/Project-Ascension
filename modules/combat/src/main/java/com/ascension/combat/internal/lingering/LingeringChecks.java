package com.ascension.combat.internal.lingering;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.api.lingering.LingeringKind.Again;
import com.ascension.combat.api.lingering.LingeringKind.Share;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.net.LingeringBeatPayload;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.rune.RuneSlot;
import com.ascension.combat.internal.rune.Runes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Damage over time on a real server (docs/technical/lingering-damage.md), for {@code DamageChecks}, which calls {@link #tick} once a tick until it says it
 * is done. The rules as arithmetic are {@code LingeringLedgerTest}'s; here it is what a beat does to a real target, and what it must not do.
 */
public final class LingeringChecks {

    private static final ResourceKey<LingeringKind> SLOW_BURN =
            ResourceKey.create(LingeringKind.REGISTRY, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "slow_burn"));
    private static final float HEALTH = 6000.0f;
    /** One percent of {@link #HEALTH} over six beats. */
    private static final float BEAT = 10.0f;

    /** One target, watched every tick: when it lost health, and how much. */
    private static final class Watched {
        private final Mob mob;
        private final List<Integer> at = new ArrayList<>();
        private float before;
        private float lost;

        private Watched(Mob mob) {
            this.mob = mob;
            this.before = mob.getHealth();
        }

        private void look(int now) {
            if (before - mob.getHealth() > 1e-3f) {
                at.add(now);
                lost += before - mob.getHealth();
            }
            before = mob.getHealth();
        }
    }

    private static int now = -1;
    private static Vec3 came;
    private static final List<Watched> ALL = new ArrayList<>();
    private static final List<Watched> BOSSES = new ArrayList<>();
    private static Watched fast;
    private static Watched once;
    private static Watched resists;
    private static Watched armoured;
    private static Watched each;
    private static Watched stack;
    private static Watched debt;
    private static Watched stolen;
    private static Watched dies;
    private static Watched leaves;
    private static Mob other;
    private static Holder<LingeringKind> eachKind;
    private static Holder<LingeringKind> stackKind;
    private static Holder<LingeringKind> debtKind;
    private static Holder<LingeringKind> steelKind;

    private LingeringChecks() {
    }

    /** @return true once there is nothing left to wait for */
    public static boolean tick(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect, Supplier<List<LingeringBeatPayload>> told) {
        now++;
        if (now == 0) {
            begin(level, player, expect);
            return false;
        }
        ALL.forEach(watched -> watched.look(now));
        if (now <= 60 && now % 4 == 0) {
            Lingering.set(fast.mob, player, SLOW_BURN, 1.0f, 0.0f);
        }
        if (now == 5) {
            expect.accept("a weaker one from somebody else changes nothing", !Lingering.set(stolen.mob, other, SLOW_BURN, 1.0f, 0.0f));
            Lingering.setHeld(level, stack.mob, player, stackKind, 1.0f, 0.0f);
            Lingering.setHeld(level, stack.mob, player, stackKind, 1.0f, 0.0f);
            Lingering.setHeld(level, stack.mob, player, stackKind, 1.0f, 0.0f);
        }
        if (now == 15) {
            leaves.mob.discard();
        }
        if (now == 25) {
            expect.accept("a beat has landed on the one who left before it went (" + leaves.at + ")", leaves.at.size() == 1);
            Lingering.setHeld(level, debt.mob, null, debtKind, 0.0f, 60.0f);
        }
        if (now < 150) {
            return false;
        }
        end(level, player, expect, told.get());
        return true;
    }

    private static void begin(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        came = player.position();
        player.teleportTo(came.x, 260.0, came.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        page(player, null, null, null);
        eachKind = kind(level, "lingering_magic", Again.EACH, 1);
        stackKind = kind(level, "lingering_magic", Again.STACK, 3);
        debtKind = kind(level, "lingering_magic", Again.ADD, 1);
        steelKind = kind(level, "lingering", Again.ONE, 1);
        other = husk(level, player, 0, 0.0, 0.0).mob;
        fast = husk(level, player, 1, 0.0, 0.0);
        once = husk(level, player, 2, 0.0, 0.0);
        resists = husk(level, player, 3, 0.0, 100.0);
        armoured = husk(level, player, 4, 100.0, 0.0);
        each = husk(level, player, 5, 0.0, 0.0);
        stack = husk(level, player, 6, 0.0, 0.0);
        debt = husk(level, player, 7, 0.0, 0.0);
        stolen = husk(level, player, 8, 0.0, 0.0);
        dies = husk(level, player, 9, 0.0, 0.0);
        leaves = husk(level, player, 10, 0.0, 0.0);
        dies.mob.setHealth(1.5f * BEAT);
        dies.before = dies.mob.getHealth();

        for (Watched watched : List.of(fast, once, resists, leaves)) {
            expect.accept("it can be set", Lingering.set(watched.mob, player, SLOW_BURN, 1.0f, 0.0f));
        }
        Lingering.set(dies.mob, player, SLOW_BURN, 0.0f, 6.0f * BEAT);
        Lingering.set(stolen.mob, player, SLOW_BURN, 2.0f, 0.0f);
        Lingering.setHeld(level, armoured.mob, player, steelKind, 1.0f, 0.0f);
        Lingering.setHeld(level, each.mob, player, eachKind, 1.0f, 0.0f);
        Lingering.setHeld(level, each.mob, other, eachKind, 1.0f, 0.0f);
        Lingering.setHeld(level, stack.mob, player, stackKind, 1.0f, 0.0f);
        Lingering.setHeld(level, debt.mob, null, debtKind, 0.0f, 60.0f);
        expect.accept("an unknown kind does nothing",
                !Lingering.set(once.mob, player, ResourceKey.create(LingeringKind.REGISTRY, ResourceLocation.withDefaultNamespace("nothing")), 1.0f, 0.0f));

        for (String name : List.of("minecraft:warden", "minecraft:wither", "minecraft:ender_dragon", "cataclysm:ender_golem", "cataclysm:ender_guardian",
                "cataclysm:ignis", "cataclysm:netherite_monstrosity")) {
            ResourceLocation id = ResourceLocation.parse(name);
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(id) && BuiltInRegistries.ENTITY_TYPE.get(id).create(level) instanceof Mob boss) {
                // In a ring close by: Cataclysm's bosses take less from anybody beyond their range, and nothing from half as far again.
                // The Ender Golem's range is the shortest: nine blocks is already half as far again.
                double away = name.endsWith("golem") ? 5.5 : 12.0;
                Watched watched = add(level, boss, player.position().add(new Vec3(away, 0.0, 0.0).yRot(BOSSES.size() * 0.9f)));
                BOSSES.add(watched);
                Lingering.set(boss, player, SLOW_BURN, 1.0f, 0.0f);
            }
        }
    }

    private static void end(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect, List<LingeringBeatPayload> told) {
        try {
            expect.accept("one hit: six beats, ten ticks apart " + once.at, once.at.equals(List.of(11, 21, 31, 41, 51, 61)));
            expect.accept("and 1% of its health in all (" + once.lost + ")", near(once.lost, 6 * BEAT));
            expect.accept("a weapon that sets it every fourth tick never moves a beat " + fast.at,
                    fast.at.equals(List.of(11, 21, 31, 41, 51, 61, 71, 81, 91, 101, 111, 121)));
            expect.accept("and no beat of it is worth more (" + fast.lost + ")", near(fast.lost, 12 * BEAT));
            expect.accept("Magic Resist 100 halves a magic one (" + resists.lost + ")", near(resists.lost, 3 * BEAT));
            expect.accept("Armor 100 halves a physical one (" + armoured.lost + ")", near(armoured.lost, 3 * BEAT));
            expect.accept("one for each attacker: two run side by side (" + each.lost + ")", near(each.lost, 12 * BEAT));
            expect.accept("a stack grows to three and no further (" + stack.lost + ")", stack.lost > 17 * BEAT && stack.lost < 18.1f * BEAT);
            expect.accept("a debt is paid whole, what was added too (" + debt.lost + ")", near(debt.lost, 120.0f));
            expect.accept("the stronger one ran on to its end (" + stolen.lost + ")", near(stolen.lost, 12 * BEAT));
            expect.accept("it can kill, at its second beat " + dies.at, dies.mob.isDeadOrDying() && dies.at.equals(List.of(11, 21)));
            expect.accept("and the kill is the player's", dies.mob.getKillCredit() == player);
            expect.accept("the ledger is empty when all is over (" + Lingering.carriers(level) + ")", Lingering.carriers(level) == 0);
            expect.accept("a player nearby is told of each beat (" + told.stream().filter(beat -> beat.targetId() == once.mob.getId()).count() + " of six)",
                    told.stream().filter(beat -> beat.targetId() == once.mob.getId()).count() == 6);
            expect.accept("and by whom", told.stream().allMatch(beat -> beat.byId() == player.getId() || beat.byId() == other.getId() || beat.byId() == -1));

            for (Watched boss : BOSSES) {
                float whole = (float) (boss.mob.getMaxHealth() * 0.01 * MagicDamage.passThrough(boss.mob, player));
                if (boss.lost < 0.75f * whole && boss.mob.getType().toString().endsWith("ender_golem")) {
                    whole /= 2.0f; // asleep it takes half of everything but the game's own magic
                }
                expect.accept(BuiltInRegistries.ENTITY_TYPE.getKey(boss.mob.getType()) + ": 1% of " + boss.mob.getMaxHealth() + " through its Magic Resist is " + whole
                        + ", and it lost " + boss.lost + " " + boss.at, Math.abs(boss.lost - whole) < 0.02f * whole);
            }
            quiet(level, player, expect);
            nothingAnswers(level, player, expect);
            onAPlayer(level, player, expect);
        } finally {
            ALL.forEach(watched -> watched.mob.discard());
            page(player, null, null, null);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.teleportTo(came.x, came.y, came.z);
        }
    }

    /** A beat shows nothing, pushes nothing, and takes nothing from the hit before or after it. */
    private static void quiet(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        Mob mob = once.mob;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.hurtTime = 0;
        mob.invulnerableTime = 0;
        float lost = beat(level, mob, player);
        expect.accept("a beat makes no red flash, no push, and no half second of safety", near(lost, BEAT) && mob.hurtTime == 0 && mob.getDeltaMovement().equals(Vec3.ZERO)
                && mob.invulnerableTime == 0);
        float before = mob.getHealth();
        mob.hurt(level.damageSources().playerAttack(player), 20.0f);
        expect.accept("the hit after it counts whole (" + (before - mob.getHealth()) + ")", near(before - mob.getHealth(), 20.0f));
        int frames = mob.invulnerableTime;
        lost = beat(level, mob, player);
        expect.accept("a beat inside a hit's half second counts whole too (" + lost + ")", near(lost, BEAT) && mob.invulnerableTime == frames);
        before = mob.getHealth();
        mob.hurt(level.damageSources().playerAttack(player), 25.0f);
        expect.accept("and the half second still knows the hit before it (" + (before - mob.getHealth()) + ")", near(before - mob.getHealth(), 5.0f));
    }

    /** With every weapon, every rune and every enchantment of ours: a beat is worth what it is worth, nobody else is hurt, and nothing it could set off is set off. */
    private static void nothingAnswers(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        Mob mob = once.mob;
        Mob near = husk(level, player, 2, 0.0, 0.0).mob;
        List<ItemStack> weapons = new ArrayList<>();
        BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "legendary")))
                .ifPresent(all -> all.forEach(item -> weapons.add(new ItemStack(item))));
        ItemStack enchanted = new ItemStack(Items.NETHERITE_SWORD);
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().filter(e -> e.value().canEnchant(enchanted) && !e.is(net.minecraft.tags.EnchantmentTags.CURSE))
                .forEach(e -> enchanted.enchant(e, e.value().getMaxLevel()));
        weapons.add(enchanted);
        List<String> wrong = new ArrayList<>();
        for (ItemStack weapon : weapons) {
            player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
            player.doTick();
            // What the weapon gives by being held (Penetration, say) counts; a proc of it would show on top.
            float due = (float) (BEAT * MagicDamage.passThrough(mob, player));
            float lost = beat(level, mob, player) + beat(level, mob, player);
            if (!near(lost, 2 * due) || near.getHealth() < near.getMaxHealth()) {
                wrong.add(weapon.getHoverName().getString() + " " + lost / 2);
            }
        }
        expect.accept(weapons.size() + " weapons and pieces in hand, and none adds to a beat " + wrong, wrong.isEmpty());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        wrong.clear();
        int runes = 0;
        for (var entry : Runes.registry(player).entrySet()) {
            RuneDefinition rune = entry.getValue();
            if (rune.path().isEmpty() || rune.slot() == RuneSlot.SHARD) {
                continue;
            }
            runes++;
            ResourceLocation id = entry.getKey().location();
            page(player, rune.path().get(), rune.slot() == RuneSlot.KEYSTONE ? id : null, rune.slot() == RuneSlot.KEYSTONE ? null : id);
            player.setHealth(1.0f);
            float lost = beat(level, mob, player) + beat(level, mob, player);
            // It makes all magic stronger the longer a fight goes on: that is meant, a proc is not.
            boolean stronger = id.getPath().equals("slow_burn");
            if (stronger ? lost > 2.21f * BEAT : !near(lost, 2 * BEAT) || near.getHealth() < near.getMaxHealth()) {
                wrong.add(id.getPath() + " " + lost / 2);
            }
            if (id.getPath().equals("siphon")) {
                expect.accept("Siphon does heal from a beat (" + (player.getHealth() - 1.0f) + ")", player.getHealth() > 1.0f);
            }
        }
        expect.accept(runes + " runes, and none answers a beat " + wrong, wrong.isEmpty());
        player.setHealth(player.getMaxHealth());
        page(player, null, null, null);
        near.discard();
    }

    /** On a player: what they wear and their runes do not answer it, and armour is not worn out by it. */
    private static void onAPlayer(ServerLevel level, ServerPlayer player, BiConsumer<String, Boolean> expect) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        player.getAttribute(Attributes.MAX_HEALTH).addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "lingering_checks"), 200.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        player.doTick();
        player.setHealth(player.getMaxHealth());
        player.setAbsorptionAmount(0.0f);
        other.setHealth(other.getMaxHealth());
        List<String> wrong = new ArrayList<>();
        for (var entry : Runes.registry(player).entrySet()) {
            RuneDefinition rune = entry.getValue();
            ResourceLocation id = entry.getKey().location();
            if (!id.getPath().equals("not_yet") && rune.path().orElse(null) != RunePath.BULWARK || rune.slot() == RuneSlot.SHARD) {
                continue;
            }
            page(player, rune.path().get(), rune.slot() == RuneSlot.KEYSTONE ? id : null, rune.slot() == RuneSlot.KEYSTONE ? null : id);
            float due = (float) (BEAT * MagicDamage.passThrough(player, other));
            player.setHealth(player.getMaxHealth());
            float lost = beat(level, player, other);
            if (!near(lost, due) || other.getHealth() < other.getMaxHealth()) {
                wrong.add(id.getPath() + " " + lost + " of " + due);
            }
        }
        expect.accept("no Bulwark rune, nor Not Yet, answers a beat on its wearer " + wrong, wrong.isEmpty());
        page(player, null, null, null);
        player.setHealth(player.getMaxHealth());
        Lingering.deal(level, player, new LingeringLedger.Beat(player.getUUID(), steelKind, other.getUUID(), BEAT));
        expect.accept("a beat does not wear armour out (" + chest.getDamageValue() + ")", chest.getDamageValue() == 0);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.getAttribute(Attributes.MAX_HEALTH).removeModifier(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "lingering_checks"));
        player.setHealth(player.getMaxHealth());
    }

    private static float beat(ServerLevel level, LivingEntity target, LivingEntity by) {
        Holder<LingeringKind> kind = Lingering.kind(level, SLOW_BURN).orElseThrow();
        float before = target.getHealth() + target.getAbsorptionAmount();
        Lingering.deal(level, target, new LingeringLedger.Beat(target.getUUID(), kind, by.getUUID(), BEAT));
        return before - target.getHealth() - target.getAbsorptionAmount();
    }

    private static Holder<LingeringKind> kind(ServerLevel level, String type, Again again, int stacks) {
        var damage = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, type)));
        return Holder.direct(new LingeringKind(damage, 0xFFFFFF, 60, 10, new Share(0.0, 0.01), Map.of(), Optional.empty(), again, stacks));
    }

    private static void page(ServerPlayer player, RunePath path, ResourceLocation keystone, ResourceLocation minor) {
        player.getData(CombatAttachments.RUNE_PAGE).set(path == null ? RunePage.EMPTY : new RunePage(Optional.of(path), Optional.ofNullable(keystone),
                minor == null ? List.of() : List.of(minor), Optional.empty(), List.of(), List.of()));
        RuneModifiers.refresh(player);
        player.doTick();
    }

    private static Watched husk(ServerLevel level, Entity by, int place, double armor, double magicResist) {
        Watched watched = add(level, EntityType.HUSK.create(level), by.position().add(3.0 + place * 1.5, 0.0, 0.0));
        watched.mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        watched.mob.getAttribute(Attributes.MAX_HEALTH).removeModifiers();
        watched.mob.setHealth(HEALTH);
        watched.before = HEALTH;
        watched.mob.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        watched.mob.getAttribute(CombatAttributes.ARMOR).removeModifiers();
        watched.mob.getAttribute(CombatAttributes.MAGIC_RESIST).removeModifiers();
        watched.mob.getAttribute(CombatAttributes.ARMOR).setBaseValue(armor);
        watched.mob.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(magicResist);
        return watched;
    }

    private static Watched add(ServerLevel level, Mob mob, Vec3 at) {
        mob.moveTo(at.x, at.y, at.z);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        Watched watched = new Watched(mob);
        ALL.add(watched);
        return watched;
    }

    private static boolean near(float is, float due) {
        return Math.abs(is - due) <= 0.02f + 0.002f * Math.abs(due);
    }
}
