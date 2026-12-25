package com.ascension.combat.internal.dev;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.mechanics.DamageKinds;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.mechanics.MagicHitPulse;
import com.ascension.combat.internal.mobs.DifficultyScaling;
import com.ascension.combat.internal.net.MagicHitPayload;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * A development aid, dormant unless a file named {@code damage-checks.txt} sits in the game directory:
 * on a dedicated server it plays the physical-or-magic rule (docs/technical/damage-kinds.md) through
 * the real damage event, prints {@code PASS} or {@code FAIL} lines tagged {@code [damage-checks]}, and
 * stops the server. No client and no player are involved: the target is a pig given a known Armor and
 * Magic Resist, hurt directly with the damage sources the game's own mobs use.
 *
 * <p>The target starts with Magic Resist 100 and Armor 0 (a hit that gets through the Magic Resist is
 * halved) and then the other way round (Armor 100, Magic Resist 0). So for each kind of attack the
 * numbers say which defence it met: a blast halved by Magic Resist and not by Armor is a magic hit.
 */
public final class DamageChecks {

    private static final String TRIGGER = "damage-checks.txt";
    private static final float HIT = 20.0f;
    private static final float TOLERANCE = 0.02f;

    private static MinecraftServer server;
    private static int settle;
    private static boolean armed;
    private static boolean finished;
    private static int checks;
    private static int failures;
    private static FakeConnection connection;
    private static ServerPlayer standIn;
    private static boolean lingeringDone;
    private static boolean runesDone;

    private DamageChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        try {
            Files.deleteIfExists(trigger);
        } catch (IOException e) {
            return;
        }
        armed = true;
        gameBus.addListener((ServerStartedEvent event) -> server = event.getServer());
        gameBus.addListener(DamageChecks::onTick);
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (!armed || finished || server == null) {
            return;
        }
        settle++;
        // Part one once the world has settled; part two eighty ticks later, when the stand-in player has finished
        // joining and its sixty ticks of join protection are over (a hit before that does nothing at all).
        if (settle == 200) {
            guarded(() -> run(server.overworld()));
        } else if (settle == 280) {
            guarded(() -> runPlayer(server.overworld()));
        } else if (settle == 300) {
            guarded(DamageChecks::checkEndlessHungerCeiling);
        } else if (settle == 310) {
            guarded(DamageChecks::checkEnchantable);
        } else if (settle == 320) {
            guarded(DamageChecks::checkEndlessHungerBase);
        } else if (settle == 330) {
            guarded(() -> checkEnchantDamage(server.overworld()));
        } else if (settle == 340) {
            guarded(() -> checkLootingAndSweeping(server.overworld()));
        } else if (settle == 350) {
            guarded(() -> checkLegendaryWeapons(server.overworld()));
        } else if (settle == 360) {
            guarded(DamageChecks::checkGrowthNodes);
        } else if (settle == 370) {
            guarded(() -> checkRunes(server.overworld()));
        } else if (settle == 380) {
            guarded(() -> checkItemAudit(server.overworld()));
        } else if (settle == 385) {
            guarded(() -> checkHeartwood(server.overworld()));
        } else if (settle == 387) {
            guarded(() -> checkHuntPierces(server.overworld()));
        } else if (settle == 388) {
            log("--- the enchantments of 2026-12-26");
            guarded(() -> com.ascension.combat.internal.enchanting.EnchantChecks.run(server.overworld(), standIn, (what, holds) -> expect(what, holds, true)));
        } else if (settle == 390) {
            guarded(DamageChecks::checkAbilityKeys);
            guarded(() -> checkStasis(server.overworld()));
            log("--- ultimates");
            guarded(() -> com.ascension.combat.internal.ultimate.UltimateChecks.run(server.overworld(), standIn, (what, holds) -> expect(what, holds, true)));
            guarded(() -> com.ascension.combat.internal.finisher.FinisherChecks.run(server.overworld(), standIn, (what, holds) -> expect(what, holds, true)));
            log("--- damage over time");
            connection.forget();
        } else if (settle > 390) {
            boolean[] done = {true};
            guarded(() -> done[0] = lingeringDone || com.ascension.combat.internal.lingering.LingeringChecks.tick(server.overworld(), standIn, (what, holds) -> expect(what, holds, true),
                    () -> connection.sent(com.ascension.combat.internal.net.LingeringBeatPayload.class)));
            if (done[0] && !runesDone) {
                lingeringDone = true;
                boolean[] over = {true};
                guarded(() -> over[0] = com.ascension.combat.internal.rune.RuneChecks.tick(server.overworld(), standIn, (what, holds) -> expect(what, holds, true),
                        () -> connection.sent(com.ascension.combat.internal.net.StarCallPayload.class)));
                runesDone = over[0];
            }
            if (runesDone) {
                finished = true;
                log("RESULT: " + checks + " checks, " + failures + " failures");
                server.halt(false);
            }
        }
    }

    private static void guarded(Runnable part) {
        try {
            part.run();
        } catch (RuntimeException e) {
            fail("the checks threw " + e);
            e.printStackTrace();
        }
    }

    private static void run(ServerLevel level) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        Pig pig = EntityType.PIG.create(level);
        if (zombie == null || pig == null) {
            fail("could not make the stand-in mobs");
            return;
        }
        pig.moveTo(level.getSharedSpawnPos().getX() + 0.5, level.getSharedSpawnPos().getY() + 1.0,
                level.getSharedSpawnPos().getZ() + 0.5);
        level.addFreshEntity(pig);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);

        var damage = level.damageSources();
        Entity warden = EntityType.WARDEN.create(level);
        WitherSkull witherSkull = EntityType.WITHER_SKULL.create(level);
        Arrow arrow = EntityType.ARROW.create(level);

        checkBossHealth(level);
        checkHealthAcrossUnload(level);

        log("--- the tags");
        var damageTypes = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        for (ResourceKey<DamageType> key : List.of(
                DamageTypes.EXPLOSION, DamageTypes.SONIC_BOOM, DamageTypes.LAVA, DamageTypes.ON_FIRE, DamageTypes.LIGHTNING_BOLT,
                DamageTypes.MAGIC, DamageTypes.INDIRECT_MAGIC, DamageTypes.WITHER, DamageTypes.WITHER_SKULL, DamageTypes.DRAGON_BREATH)) {
            Holder<DamageType> type = damageTypes.getHolderOrThrow(key);
            expect(key.location() + " is magic", type.is(DamageKinds.MAGIC), true);
        }
        for (ResourceKey<DamageType> key : List.of(
                DamageTypes.MOB_ATTACK, DamageTypes.PLAYER_ATTACK, DamageTypes.ARROW, DamageTypes.MOB_PROJECTILE, DamageTypes.THORNS,
                DamageTypes.FALL, DamageTypes.DROWN, DamageTypes.STARVE, DamageTypes.GENERIC, DamageTypes.CACTUS)) {
            Holder<DamageType> type = damageTypes.getHolderOrThrow(key);
            expect(key.location() + " is not magic", type.is(DamageKinds.MAGIC), false);
        }

        // ---- Magic Resist 100, Armor 0: a magic hit is halved, a physical one is not -----------------
        log("--- Magic Resist 100, Armor 0");
        setStat(pig, CombatAttributes.MAGIC_RESIST, 100.0);
        setStat(pig, CombatAttributes.ARMOR, 0.0);
        hit("a zombie's fist (physical)", pig, damage.mobAttack(zombie), HIT);
        if (warden != null) {
            hit("the Warden's fist (physical)", pig, damage.mobAttack((LivingEntity) warden), HIT);
            hit("the Warden's sonic boom (magic)", pig, damage.sonicBoom(warden), HIT / 2);
        }
        hit("a Creeper's blast (magic)", pig, damage.explosion(null, zombie), HIT / 2);
        hit("burning (magic)", pig, damage.onFire(), HIT / 2);
        hit("lava (magic)", pig, damage.lava(), HIT / 2);
        hit("standing in fire (magic)", pig, damage.inFire(), HIT / 2);
        hit("lightning (magic)", pig, damage.lightningBolt(), HIT / 2);
        hit("poison or a potion (magic)", pig, damage.magic(), HIT / 2);
        hit("a witch's potion (magic)", pig, damage.indirectMagic(zombie, zombie), HIT / 2);
        hit("the Wither's decay (magic)", pig, damage.wither(), HIT / 2);
        hit("the dragon's breath (magic)", pig, damage.source(DamageTypes.DRAGON_BREATH, zombie), HIT / 2);
        if (witherSkull != null) {
            hit("a Wither skull (magic)", pig, damage.witherSkull(witherSkull, zombie), HIT / 2);
        }
        if (arrow != null) {
            // Every arrow carries its shooter's Attack Damage on top (PhysicalDamage.applyArrowAttackDamage).
            hit("a skeleton's arrow (physical, plus the shooter's Attack Damage)", pig, damage.arrow(arrow, zombie),
                    HIT + (float) zombie.getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        hit("a fall (neither)", pig, damage.fall(), HIT);
        hit("starving (neither)", pig, damage.starve(), HIT);

        // ---- The other way round: Armor 100, Magic Resist 0 ------------------------------------------
        log("--- Armor 100, Magic Resist 0");
        setStat(pig, CombatAttributes.MAGIC_RESIST, 0.0);
        setStat(pig, CombatAttributes.ARMOR, 100.0);
        hit("a zombie's fist (physical) is halved by Armor", pig, damage.mobAttack(zombie), HIT / 2);
        hit("a Creeper's blast (magic) ignores Armor", pig, damage.explosion(null, zombie), HIT);
        hit("lava (magic) ignores Armor", pig, damage.lava(), HIT);
        hit("the sonic boom (magic) ignores Armor", pig, damage.sonicBoom(zombie), HIT);

        // ---- Our own magic hits are cut once, not twice ----------------------------------------------
        log("--- our own magic hits");
        setStat(pig, CombatAttributes.MAGIC_RESIST, 100.0);
        setStat(pig, CombatAttributes.ARMOR, 0.0);
        pig.setHealth(pig.getMaxHealth());
        float before = pig.getHealth();
        pig.invulnerableTime = 0;
        MagicDamage.applyStandalone(pig, damage.magic(), HIT);
        expectNear("a rune's or an item's magic strike is cut by Magic Resist once, not twice", before - pig.getHealth(), HIT / 2);
        pig.setHealth(pig.getMaxHealth());
        before = pig.getHealth();
        pig.invulnerableTime = 0;
        MagicDamage.hurtSettled(pig, damage.magic(), HIT);
        expectNear("a cost the wearer pays (Protean Mask's backfire) is not softened", before - pig.getHealth(), HIT);

        // ---- Magic Penetration cuts the resist --------------------------------------------------------
        log("--- Magic Penetration");
        zombie.getAttribute(CombatAttributes.MAGIC_PENETRATION_PERCENT).setBaseValue(0.5);
        hit("a blast from a 50% Magic Penetration attacker meets Magic Resist 50", pig, damage.explosion(null, zombie),
                (float) (HIT * Math.pow(0.5, 0.5)));
        zombie.getAttribute(CombatAttributes.MAGIC_PENETRATION_PERCENT).setBaseValue(0.0);

        // ---- Cataclysm, when it is in the game --------------------------------------------------------
        log("--- Cataclysm");
        EntityType<?> fireball = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "ignis_fireball"));
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.fromNamespaceAndPath("cataclysm", "ignis_fireball"))) {
            log("SKIP Cataclysm is not loaded");
        } else {
            Entity ignisFireball = fireball.create(level);
            expect("Ignis' fireball is in the magic-attack list", ignisFireball != null && ignisFireball.getType().is(DamageKinds.MAGIC_ATTACK), true);
            if (ignisFireball != null) {
                hit("Ignis' fireball (generic projectile type, magic by its entity)", pig, damage.mobProjectile(ignisFireball, zombie), HIT / 2);
            }
            if (arrow != null) {
                hit("the same projectile type from an arrow stays physical", pig, damage.mobProjectile(arrow, zombie),
                        HIT + (float) zombie.getAttributeValue(Attributes.ATTACK_DAMAGE));
            }
            var flameStrike = ResourceLocation.fromNamespaceAndPath("cataclysm", "flame_strike");
            damageTypes.getHolder(ResourceKey.create(Registries.DAMAGE_TYPE, flameStrike))
                    .ifPresentOrElse(
                            type -> expect("Cataclysm's flame strike type is magic", type.is(DamageKinds.MAGIC), true),
                            () -> fail("Cataclysm's flame_strike damage type is missing"));
            var golem = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "ender_golem")).create(level);
            if (golem instanceof LivingEntity livingGolem) {
                hit("the Ender Golem's fist (physical), as hard as its share says", pig, damage.mobAttack(livingGolem),
                        HIT * (float) com.ascension.combat.internal.mobs.MobBlows.times((net.minecraft.world.entity.Mob) livingGolem));
            }
        }

        pig.discard();
        checkMobBlows(level);

        // The stand-in player for part two: joins now, is hurt eighty ticks later.
        UUID id = UUID.nameUUIDFromBytes("OfflinePlayer:DamageChecks".getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(id, "DamageChecks");
        connection = new FakeConnection();
        standIn = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(connection, standIn, CommonListenerCookie.createInitial(profile, false));
        // The test worlds default to creative, where nobody can be hurt. A stand-in saved in stasis (invulnerable) by an earlier run starts clean.
        standIn.setGameMode(GameType.SURVIVAL);
        standIn.setInvulnerable(false);
    }

    /** Part two: the screen tint reaches a real player on a real (stand-in) connection, for magic hits only. */
    private static void runPlayer(ServerLevel level) {
        log("--- the screen tint");
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (standIn == null || zombie == null) {
            fail("no stand-in player");
            return;
        }
        checkMostOfAHit(level);
        checkNothingHeldBack(level);
        checkArrowsOnBosses(level);
        var damage = level.damageSources();

        connection.forget();
        expect("a blast landed on the player", hurtPlayer(damage.explosion(null, zombie), 4.0f) > 0.0f, true);
        var blast = connection.sent(MagicHitPayload.class);
        expectCount("a blast tells the player once", blast.size(), 1);
        if (!blast.isEmpty()) {
            float strength = blast.get(0).strength();
            expect("and the pulse is between the weakest and the strongest (" + strength + ")",
                    strength >= MagicHitPulse.MIN_STRENGTH && strength <= 1.0f, true);
        }

        connection.forget();
        expect("a zombie's fist landed on the player", hurtPlayer(damage.mobAttack(zombie), 4.0f) > 0.0f, true);
        expectCount("a zombie's fist tells the player nothing", connection.sent(MagicHitPayload.class).size(), 0);

        connection.forget();
        expect("a fall landed on the player", hurtPlayer(damage.fall(), 4.0f) > 0.0f, true);
        expectCount("a fall tells the player nothing", connection.sent(MagicHitPayload.class).size(), 0);

        connection.forget();
        expect("lava landed on the player", hurtPlayer(damage.lava(), 4.0f) > 0.0f, true);
        expectCount("lava tells the player once", connection.sent(MagicHitPayload.class).size(), 1);

        connection.forget();
        standIn.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(300.0);
        float taken = hurtPlayer(damage.explosion(null, zombie), 0.0f);
        expect("a hit of no damage did nothing", taken <= 0.0f, true);
        expectCount("and tells the player nothing", connection.sent(MagicHitPayload.class).size(), 0);
        standIn.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(0.0);

        // Part three: Endless Hunger's swing speed, a few ticks later so its per-tick effect has run.
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.ENDLESS_HUNGER.get()));
        standIn.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_attack_damage"),
                500.0, AttributeModifier.Operation.ADD_VALUE));
    }

    /** With 500 more Attack Damage than any build has, Endless Hunger still may not swing faster than its ceiling. */
    private static void checkEndlessHungerCeiling() {
        log("--- Endless Hunger's swing speed");
        tickStandIn();
        double speed = standIn.getAttributeValue(Attributes.ATTACK_SPEED);
        expect("Endless Hunger with 500 extra Attack Damage swings at its ceiling of 3 a second, no faster (got "
                + String.format("%.2f", speed) + ")", Math.abs(speed - 3.0) < 0.01, true);
        standIn.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_attack_damage"));
    }

    /**
     * Every one of the 26 combat items says whether the game lets it take an enchantment, by role: a sword takes the
     * weapon set (Sharpness, Keen Edge), a bow Power, armour Protection, boots Feather Falling, and all of them Mending and
     * Soulbound; the two off-hand relics are not damageable items, so they take nothing (vanilla enchants only damageable
     * items). Found missing on 2026-10-22: none of our items was in vanilla's enchantable tags.
     */
    private static void checkEnchantable() {
        var enchantments = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var legendary = BuiltInRegistries.ITEM.getTag(net.minecraft.tags.TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "legendary")));
        if (legendary.isEmpty()) {
            fail("the legendary item tag is missing");
            return;
        }
        int seen = 0;
        for (Holder<net.minecraft.world.item.Item> holder : legendary.get()) {
            seen++;
            ItemStack stack = new ItemStack(holder);
            String id = holder.unwrapKey().orElseThrow().location().getPath();
            var item = stack.getItem();
            boolean sword = item instanceof net.minecraft.world.item.SwordItem;
            boolean bow = item instanceof net.minecraft.world.item.BowItem;
            boolean armour = item instanceof net.minecraft.world.item.ArmorItem;
            boolean boots = armour && ((net.minecraft.world.item.ArmorItem) item).getType()
                    == net.minecraft.world.item.ArmorItem.Type.BOOTS;
            boolean relic = !sword && !bow && !armour;
            ItemStack enchanted = stack.copy();
            enchanted.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 1);
            expect(id + " never shimmers, enchanted or not", enchanted.isEnchanted() && !stack.hasFoil() && !enchanted.hasFoil(), true);
            var name = enchanted.getHoverName().getStyle().getColor();
            expect(id + " keeps its gold name when enchanted", name != null && name.getValue() == 0xFFB627, true);
            expect(id + " is enchantable", stack.isEnchantable(), !relic);
            if (relic) {
                continue;
            }
            expect(id + " takes Mending", supports(enchantments, stack, "minecraft", "mending"), true);
            expect(id + " takes Unbreaking", supports(enchantments, stack, "minecraft", "unbreaking"), true);
            expect(id + " takes Soulbound", supports(enchantments, stack, "ascension_combat", "soulbound"), true);
            if (sword) {
                expect(id + " takes Sharpness", supports(enchantments, stack, "minecraft", "sharpness"), true);
                expect(id + " takes Keen Edge", supports(enchantments, stack, "ascension_combat", "keen_edge"), true);
                expect(id + " takes Leech", supports(enchantments, stack, "ascension_combat", "leech"), true);
            } else if (bow) {
                expect(id + " takes Power", supports(enchantments, stack, "minecraft", "power"), true);
                expect(id + " refuses Sharpness", supports(enchantments, stack, "minecraft", "sharpness"), false);
            } else {
                expect(id + " takes Protection", supports(enchantments, stack, "minecraft", "protection"), true);
                expect(id + " refuses Sharpness", supports(enchantments, stack, "minecraft", "sharpness"), false);
                expect(id + (boots ? " takes" : " refuses") + " Feather Falling",
                        supports(enchantments, stack, "minecraft", "feather_falling"), boots);
            }
        }
        expectCount("legendary items seen", seen, 26);
    }

    /**
     * What the enchantments are worth in a real swing (2026-10-22, after the buff): the stand-in player hits a zombie, which is undead
     * and has no armour, with an iron sword plain, with Sharpness V and with Smite V, and the extra damage is read off the zombie's health.
     * Sharpness V is +5 Attack Damage, Smite V the vanilla +12.5 against the undead, and the Vitality a piece gives is read off the player.
     */
    private static void checkEnchantDamage(ServerLevel level) {
        log("--- enchantments in a real swing");
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (standIn == null || zombie == null) {
            fail("no stand-in player or zombie");
            return;
        }
        zombie.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
        level.addFreshEntity(zombie);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        zombie.getAttribute(CombatAttributes.ARMOR).setBaseValue(0.0);
        // A huge attack speed, so every swing is at full strength whatever the cooldown.
        standIn.getAttribute(Attributes.ATTACK_SPEED).addTransientModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing"), 1000.0,
                AttributeModifier.Operation.ADD_VALUE));

        float plain = swing(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD), zombie);
        ItemStack sharp = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        sharp.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
        float sharpDamage = swing(sharp, zombie);
        ItemStack smite = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        smite.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SMITE), 5);
        float smiteDamage = swing(smite, zombie);

        // The zombie carries some Armor of its difficulty tier, which cuts every point the same way, so the bonus is checked after it.
        float through = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(
                zombie.getAttributeValue(CombatAttributes.ARMOR));
        log("plain " + plain + ", Sharpness V " + sharpDamage + ", Smite V " + smiteDamage + ", the zombie lets "
                + String.format("%.4f", through) + " through");
        expect("a plain swing does damage (got " + plain + ")", plain > 0.0f, true);
        expectNear("Sharpness V adds 7.5 damage to a swing, after the zombie's Armor", sharpDamage - plain, 7.5f * through);
        // Smite V is +5 Attack Damage against anything (one point a level) and vanilla's +12.5 on top against the undead: 17.5 in all.
        expectNear("Smite V adds 17.5 damage to a swing at the undead (5 Attack Damage and vanilla's 12.5), after its Armor",
                smiteDamage - plain, 17.5f * through);
        // The 5 Attack Damage is a real attribute, so it reaches the abilities that scale off it: Veigo's Blade takes a share of the
        // target's current health for each point, so the same Veigo with Smite V must beat the plain one by more than the flat part.
        ItemStack veigo = new ItemStack(CombatContent.VEIGOS_BLADE.get());
        float veigoPlain = swing(veigo, zombie);
        ItemStack veigoSmite = new ItemStack(CombatContent.VEIGOS_BLADE.get());
        veigoSmite.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SMITE), 5);
        float veigoSmiteDamage = swing(veigoSmite, zombie);
        log("Veigo's Blade plain " + veigoPlain + ", with Smite V " + veigoSmiteDamage);
        expect("Smite V makes Veigo's Blade hit for more than the flat 12.5 (its Attack Damage scaling saw the bonus)",
                veigoSmiteDamage - veigoPlain > 17.5f * through + 50.0f, true);
        // A zombie is not an arthropod: Bane of Arthropods adds only its 5 Attack Damage against it, not vanilla's 12.5.
        ItemStack bane = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        bane.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BANE_OF_ARTHROPODS), 5);
        expectNear("Bane of Arthropods adds only its 5 Attack Damage against a zombie", swing(bane, zombie) - plain, 5.0f * through);

        standIn.getAttribute(Attributes.ATTACK_SPEED).removeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing"));
        zombie.discard();

        // Vitality III on a piece of armour: +12 Max Health over the same helmet plain.
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(CombatContent.PROTEAN_MASK.get()));
        tickStandIn();
        double healthBefore = standIn.getMaxHealth();
        ItemStack helmet = new ItemStack(CombatContent.PROTEAN_MASK.get());
        helmet.enchant(enchantments.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "vitality"))), 3);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, helmet);
        tickStandIn();
        double with = standIn.getMaxHealth();
        float itemHealth = (float) (with - healthBefore);
        log("Max Health " + healthBefore + " -> " + with + " with a Vitality III helmet over the same helmet plain");
        expectNear("Vitality III on a piece adds 15 Max Health", itemHealth, 15.0f);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);

        // The mace and the trident were vanilla's 6 at 0.6 and 9 at 1.1, which took 787 s and 286 s to kill the standard boss (a netherite sword: 222 s).
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.MACE));
        tickStandIn();
        expectNear("the mace hits for 12 (its smash from a fall is on top)", (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), 12.0f);
        expectNear("the mace swings at 0.8 a second", (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED), 0.8f);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.TRIDENT));
        tickStandIn();
        expectNear("the trident hits for 15", (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), 15.0f);
        expectNear("the trident swings at 1.5 a second", (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED), 1.5f);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /**
     * Collector's Pants add one Looting level while their wearer's kill rolls its loot, and Sweeping Edge adds magic damage to the extra targets of
     * a swing (2026-10-22). Looting is read by asking the game what level the killer's weapon has, from a listener that runs after the pants'
     * own, at the moment of the kill; Sweeping Edge by hitting two zombies in the same tick, the second as a sweep's extra target.
     */
    private static void checkLootingAndSweeping(ServerLevel level) {
        log("--- Collector's Pants and Sweeping Edge");
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var looting = enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING);
        standIn.getAttribute(Attributes.ATTACK_SPEED).addTransientModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing2"), 1000.0,
                AttributeModifier.Operation.ADD_VALUE));

        // Looting: a Looting III sword, with and without the pants, read inside the kill.
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        sword.enchant(looting, 3);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, sword);
        int[] inside = {-1};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> reader =
                event -> inside[0] = net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentLevel(looting, standIn);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, reader);
        try {
            standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, ItemStack.EMPTY);
            Zombie plainKill = EntityType.ZOMBIE.create(level);
            plainKill.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
            level.addFreshEntity(plainKill);
            plainKill.hurt(level.damageSources().playerAttack(standIn), 100000.0f);
            expectCount("a kill without the pants reads Looting 3", inside[0], 3);

            standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(CombatContent.COLLECTORS_PANTS.get()));
            inside[0] = -1;
            Zombie pantsKill = EntityType.ZOMBIE.create(level);
            pantsKill.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
            level.addFreshEntity(pantsKill);
            pantsKill.hurt(level.damageSources().playerAttack(standIn), 100000.0f);
            expectCount("a kill in the pants reads Looting 4 on a Looting 3 sword", inside[0], 4);
            expectCount("and afterwards the sword is back to Looting 3", net.minecraft.world.item.enchantment.EnchantmentHelper
                    .getEnchantmentLevel(looting, standIn), 3);
            expectCount("and the stack itself never changed", net.minecraft.world.item.enchantment.EnchantmentHelper
                    .getItemEnchantmentLevel(looting, sword), 3);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(reader);
            standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, ItemStack.EMPTY);
        }

        // Sweeping Edge: two zombies hit in the same tick, the second well out of vanilla's sweep reach.
        Zombie aimed = EntityType.ZOMBIE.create(level);
        Zombie extra = EntityType.ZOMBIE.create(level);
        aimed.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
        extra.moveTo(standIn.getX() - 6.0, standIn.getY(), standIn.getZ());
        for (Zombie zombie : new Zombie[] {aimed, extra}) {
            level.addFreshEntity(zombie);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);
        }
        ItemStack plainSword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        ItemStack sweepSword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        sweepSword.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE), 3);
        float[] plainHits = sweepPair(plainSword, aimed, extra);
        float[] sweepHits = sweepPair(sweepSword, aimed, extra);
        float ad = com.ascension.combat.internal.mechanics.AbilityScaling.attackDamage(standIn);
        float magic = 3.0f * (com.ascension.combat.internal.enchanting.SweepingEdgeEffects.MAGIC_PER_LEVEL
                + com.ascension.combat.internal.enchanting.SweepingEdgeEffects.MAGIC_PER_LEVEL_PER_AD * ad);
        float through = (float) MagicDamage.passThrough(extra, standIn);
        log("aimed target " + plainHits[0] + " -> " + sweepHits[0] + ", extra target " + plainHits[1] + " -> " + sweepHits[1]
                + " (Sweeping Edge III adds " + magic + " magic, " + through + " of it gets through)");
        expectNear("Sweeping Edge adds nothing to the target the swing was aimed at", sweepHits[0] - plainHits[0], 0.0f);
        expectNear("Sweeping Edge III adds its magic damage to the extra target, after Magic Resist", sweepHits[1] - plainHits[1], magic * through);

        // Arcane Edge: adds magic to the aimed target too (unlike Sweeping Edge), cut by Magic Resist.
        ItemStack arcaneSword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        arcaneSword.enchant(enchantments.getOrThrow(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.ENCHANTMENT,
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "arcane_edge"))), 3);
        float[] arcaneHits = sweepPair(arcaneSword, aimed, extra);
        float arcane = 3.0f * (com.ascension.combat.internal.enchanting.ArcaneEnchantEffects.BASE_PER_LEVEL
                + com.ascension.combat.internal.enchanting.ArcaneEnchantEffects.PER_LEVEL_PER_MP
                        * com.ascension.combat.internal.mechanics.AbilityScaling.magicPower(standIn));
        float arcaneThrough = (float) MagicDamage.passThrough(aimed, standIn);
        log("Arcane Edge III: aimed target " + plainHits[0] + " -> " + arcaneHits[0] + " (adds " + arcane + " magic, " + arcaneThrough
                + " of it gets through)");
        expectNear("Arcane Edge III adds its magic damage to the target hit, after Magic Resist", arcaneHits[0] - plainHits[0], arcane * arcaneThrough);

        checkLessons(level, enchantments.getOrThrow(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT,
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "lessons_of_the_fallen"))));
        checkEnchantmentLimits(level, enchantments);
        checkEnchantmentLibrary(level, enchantments);

        standIn.getAttribute(Attributes.ATTACK_SPEED).removeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing2"));
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        aimed.discard();
        extra.discard();
    }

    /** Lessons of the Fallen: a zombie's flesh becomes experience, the sword it had picked up still falls, and a boss keeps its drops. */
    private static void checkLessons(ServerLevel level, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> knowledge) {
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        sword.enchant(knowledge, 3);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, sword);
        for (EntityType<? extends LivingEntity> type : List.of(EntityType.ZOMBIE, EntityType.WARDEN, EntityType.COW)) {
            LivingEntity dead = type.create(level);
            dead.moveTo(standIn.getX(), standIn.getY() + 30.0, standIn.getZ());
            var near = dead.getBoundingBox().inflate(4.0);
            level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, near).forEach(net.minecraft.world.entity.Entity::discard);
            var drops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
            for (ItemStack stack : List.of(new ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH, 3), new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD))) {
                drops.add(new net.minecraft.world.entity.item.ItemEntity(level, dead.getX(), dead.getY(), dead.getZ(), stack));
            }
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(dead,
                    level.damageSources().playerAttack(standIn), drops, true));
            var orbs = level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, near);
            int experience = orbs.stream().mapToInt(net.minecraft.world.entity.ExperienceOrb::getValue).sum();
            boolean works = type == EntityType.ZOMBIE;
            expectCount("Lessons of the Fallen III, " + type.toShortString() + ": drops left", drops.size(), works ? 1 : 2);
            expectCount("Lessons of the Fallen III, " + type.toShortString() + ": experience for three items", experience, works ? 45 : 0);
            orbs.forEach(net.minecraft.world.entity.Entity::discard);
        }
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /**
     * The eleven legendary weapons carry the raised numbers of 2026-10-22 (Sanchit: the player was far too weak against the bosses), and
     * the two dual-wield pairs add up: the second copy of Ragefang or Endless Hunger counts its damage, and Endless Hunger its Omnivamp and
     * a swing speed that follows the sum. Real swings at a zombie with 1,000 health and no Armor of its own, so a weapon's ability can be
     * worked out by hand: Veigo's Blade takes 4% of the target's current health plus 0.075% per Attack Damage, Ragefang's blow is magic
     * itself and adds 4 magic plus 0.1 per Magic Power.
     */
    private static void checkLegendaryWeapons(ServerLevel level) {
        log("--- the legendary weapons");
        record Expected(String name, net.minecraft.world.item.Item item, float attackDamage) {
        }
        List<Expected> weapons = List.of(
                new Expected("Veigo's Blade", CombatContent.VEIGOS_BLADE.get(), 16.5f),
                new Expected("Darius's Axe", CombatContent.DARIUS_AXE.get(), 34.0f),
                new Expected("Spear of Shojin", CombatContent.SPEAR_OF_SHOJIN.get(), 31.0f),
                new Expected("Divine Sunderer", CombatContent.DIVINE_SUNDERER.get(), 25.5f),
                new Expected("Darken Blade", CombatContent.DARKEN_BLADE.get(), 28.0f),
                new Expected("Ragefang", CombatContent.RAGEFANG.get(), 9.0f),
                new Expected("Endless Hunger", CombatContent.ENDLESS_HUNGER.get(), 24.0f),
                new Expected("Wraithblade", CombatContent.WRAITHBLADE.get(), 32.0f),
                // A bow's Attack Damage is the player's 1 plus its stat.
                new Expected("Mortal Reminder", CombatContent.MORTAL_REMINDER.get(), 24.5f),
                new Expected("Heartwood of Pallas", CombatContent.HEARTWOOD_OF_PALLAS.get(), 21.0f),
                new Expected("Galeforce", CombatContent.GALEFORCE.get(), 23.0f));
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (Expected weapon : weapons) {
            standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon.item()));
            tickStandIn();
            expectNear(weapon.name() + " carries " + weapon.attackDamage() + " Attack Damage",
                    (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), weapon.attackDamage());
        }
        for (net.minecraft.world.item.Item item : List.of(CombatContent.RAGEFANG.get(), CombatContent.DARKEN_BLADE.get(), CombatContent.HEARTWOOD_OF_PALLAS.get())) {
            standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            tickStandIn();
            expectNear(item + " carries 12 Magic Power", (float) standIn.getAttributeValue(CombatAttributes.MAGIC_POWER), 12.0f);
        }
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.WRAITHBLADE.get()));
        tickStandIn();
        expectNear("Wraithblade carries no Magic Power", (float) standIn.getAttributeValue(CombatAttributes.MAGIC_POWER), 0.0f);
        expectNear("Wraithblade carries 40 Lethality", (float) standIn.getAttributeValue(CombatAttributes.LETHALITY), 40.0f);

        // Endless Hunger: one copy 7% Omnivamp; a pair 14%, 2 x 24 - 1 = 47 Attack Damage, and 2.0 a second grown by 0.6% a point.
        standIn.setHealth(standIn.getMaxHealth());
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.ENDLESS_HUNGER.get()));
        tickStandIn();
        expectNear("one Endless Hunger gives 7% Omnivamp", (float) standIn.getAttributeValue(CombatAttributes.OMNIVAMP), 0.07f);
        standIn.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(CombatContent.ENDLESS_HUNGER.get()));
        tickStandIn();
        expectNear("a pair of Endless Hunger gives 14% Omnivamp", (float) standIn.getAttributeValue(CombatAttributes.OMNIVAMP), 0.14f);
        expectNear("a pair of Endless Hunger has 47 Attack Damage", (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), 47.0f);
        expectNear("and swings at 2.56 a second, under its ceiling of 3", (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED), 2.564f);
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            fail("could not make the stand-in zombie");
            return;
        }
        zombie.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
        level.addFreshEntity(zombie);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        zombie.getAttribute(CombatAttributes.ARMOR).setBaseValue(0.0);
        standIn.getAttribute(Attributes.ATTACK_SPEED).addTransientModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing3"), 1000.0,
                AttributeModifier.Operation.ADD_VALUE));
        float armor = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(
                zombie.getAttributeValue(CombatAttributes.ARMOR));
        float magic = (float) MagicDamage.passThrough(zombie, standIn);

        float veigo = swing(new ItemStack(CombatContent.VEIGOS_BLADE.get()), zombie);
        // The zombie's health is not the 1,000 set above: the world difficulty scales a mob's health (mob_difficulty/*.json), 800 on Easy.
        expectNear("a swing of Veigo's Blade takes 16.5 plus 4% + 0.075% x 16.5 of its health, after Armor", veigo,
                (16.5f + zombie.getMaxHealth() * (0.04f + 0.00075f * 16.5f)) * armor);

        // The first hit of a Ragefang is not its third, so its magic is single; the pair swings with the second copy in the off hand.
        float ragefang = swing(new ItemStack(CombatContent.RAGEFANG.get()), zombie);
        expectNear("a swing of Ragefang is 9 plus 4 + 0.1 x 12, all of it magic", ragefang, (9.0f + 4.0f + 0.1f * 12.0f) * magic);
        expect("and its blow counts as magic", com.ascension.combat.internal.mechanics.DamageKinds.isMagic(level.damageSources().playerAttack(standIn)), true);
        standIn.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(CombatContent.RAGEFANG.get()));
        float pair = swing(new ItemStack(CombatContent.RAGEFANG.get()), zombie);
        expectNear("a swing of a pair of Ragefang is 17 plus 4 + 0.1 x 24, all magic (both copies count)", pair,
                (17.0f + 4.0f + 0.1f * 24.0f) * magic);
        log("Veigo's Blade " + veigo + ", Ragefang " + ragefang + ", a pair of Ragefang " + pair);

        standIn.getAttribute(Attributes.ATTACK_SPEED).removeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing3"));
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        zombie.discard();
    }

    /**
     * The skill tree's raised numbers (2026-10-22, Sanchit: +0.5 Attack Damage, 1 Lethality and 1 HP were nothing in the bigger picture)
     * reach a real player. The stand-in earns two boss milestones the way the game awards them (3 points each), takes six nodes by the rules
     * (three along the Power side to a notable, three Guard and Fury starts), and its attributes are read before and after: Attack Damage
     * +1 and +2 (the notable Heavy Hand), Lethality +3, Max Health +3, Magic Resist +5, Omnivamp +2%.
     */
    private static void checkGrowthNodes() {
        log("--- the skill tree's numbers on a player");
        var server = standIn.server;
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        tickStandIn();
        double health = standIn.getMaxHealth();
        double attackDamage = standIn.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double lethality = standIn.getAttributeValue(CombatAttributes.LETHALITY);
        double magicResist = standIn.getAttributeValue(CombatAttributes.MAGIC_RESIST);
        double omnivamp = standIn.getAttributeValue(CombatAttributes.OMNIVAMP);

        for (String boss : List.of("warden", "wither")) {
            var advancement = server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("ascension_combat", "growth/" + boss));
            if (advancement == null) {
                fail("no growth advancement for the " + boss);
                return;
            }
            com.ascension.combat.internal.growth.PlayerGrowth.awardIfMissing(standIn, advancement);
        }
        int points = com.ascension.combat.internal.growth.PlayerGrowth.pointsAvailable(standIn);
        log("the stand-in has " + points + " skill points to spend");
        expect("the two boss milestones leave at least the 6 points the six nodes cost", points >= 6, true);

        List<ResourceLocation> nodes = java.util.stream.Stream.of("r1_nw", "r2_nw", "r3_nw", "r1_se", "r1_s", "r1_e")
                .map(name -> ResourceLocation.fromNamespaceAndPath("ascension_combat", "web/" + name)).toList();
        var failure = com.ascension.combat.internal.growth.PlayerGrowth.takeAll(standIn, nodes);
        expect("the six nodes are all taken by the rules" + (failure == null ? "" : " (stopped at " + failure + ")"), failure == null, true);
        tickStandIn();

        expectNear("Might and Heavy Hand add 3 Attack Damage (1 and 2)",
                (float) (standIn.getAttributeValue(Attributes.ATTACK_DAMAGE) - attackDamage), 3.0f);
        expectNear("Edge adds 3 Lethality", (float) (standIn.getAttributeValue(CombatAttributes.LETHALITY) - lethality), 3.0f);
        expectNear("Vitality adds 3 Max Health", (float) (standIn.getMaxHealth() - health), 3.0f);
        expectNear("Warding adds 5 Magic Resist", (float) (standIn.getAttributeValue(CombatAttributes.MAGIC_RESIST) - magicResist), 5.0f);
        expectNear("Hunger adds 2% Omnivamp", (float) (standIn.getAttributeValue(CombatAttributes.OMNIVAMP) - omnivamp), 0.02f);
        com.ascension.combat.internal.growth.PlayerGrowth.reset(standIn);
        tickStandIn();
        expectNear("a respec gives it all back: Max Health is as it was", (float) standIn.getMaxHealth(), (float) health);
    }

    /**
     * The runes that were reworked or replaced on 2026-10-22, on a real server with the stand-in player holding each on a page: Ambush's
     * primed strike with Lethality (+100% and 25% of Armor ignored, +2% and +1% a point), Predator (+0.4% damage a Lethality point and 4
     * Lethality a kill), Overheal's shield, Arc's four strikes (one enemy takes them all,
     * two share them), a strike inside invulnerability frames doing its whole damage, and Vein Breaker following an ore across stone and
     * deepslate, keeping half the wear and sending the drops to the player.
     */
    private static void checkRunes(ServerLevel level) {
        log("--- the reworked runes");
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ResourceLocation swingId = ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_swing4");
        standIn.getAttribute(Attributes.ATTACK_SPEED).addTransientModifier(
                new AttributeModifier(swingId, 1000.0, AttributeModifier.Operation.ADD_VALUE));

        Zombie zombie = EntityType.ZOMBIE.create(level);
        Zombie second = EntityType.ZOMBIE.create(level);
        zombie.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
        second.moveTo(standIn.getX() + 40.0, standIn.getY(), standIn.getZ());
        for (Zombie z : new Zombie[] {zombie, second}) {
            level.addFreshEntity(z);
            z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);
            z.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
            z.getAttribute(CombatAttributes.ARMOR).setBaseValue(100.0);
        }
        double armorValue = zombie.getAttributeValue(CombatAttributes.ARMOR);
        float m = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(armorValue);
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);

        // ---- Ambush
        setPage(null, null);
        float plain = swing(sword, zombie);
        float raw = plain / m;
        log("armor " + armorValue + " lets " + m + " through; a plain swing " + plain + ", " + raw + " before Armor");
        setPage(com.ascension.combat.api.rune.RunePath.REAVER, "ambush");
        float primed = swing(sword, zombie);
        expectNear("an Ambush hit on an enemy that is not targeting you deals double and ignores 25% of its Armor", primed,
                raw * 2.0f * (0.25f + 0.75f * m));
        ResourceLocation lethalityId = ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_lethality");
        standIn.getAttribute(CombatAttributes.LETHALITY).addTransientModifier(
                new AttributeModifier(lethalityId, 25.0, AttributeModifier.Operation.ADD_VALUE));
        float mLethal = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(Math.max(0.0, armorValue - 25.0));
        float withLethality = swing(sword, zombie);
        expectNear("with 25 Lethality the same hit deals 2.5 times and ignores half of the Armor Lethality left", withLethality,
                raw * 2.5f * (0.5f + 0.5f * mLethal));
        zombie.setTarget(standIn);
        float notPrimed = swing(sword, zombie);
        expectNear("a hit just after it, on an enemy that targets you, is a plain hit (its Armor cut by Lethality)", notPrimed, raw * mLethal);
        standIn.removeData(com.ascension.combat.internal.rune.RuneAttachments.AMBUSH.get());
        float afterQuiet = swing(sword, zombie);
        expectNear("a hit after a quiet spell is primed even against an enemy that targets you", afterQuiet,
                raw * 2.5f * (0.5f + 0.5f * mLethal));
        standIn.getAttribute(CombatAttributes.LETHALITY).removeModifier(lethalityId);
        zombie.setTarget(null);

        // ---- Predator
        standIn.getAttribute(CombatAttributes.LETHALITY).addTransientModifier(
                new AttributeModifier(lethalityId, 50.0, AttributeModifier.Operation.ADD_VALUE));
        zombie.setTarget(standIn);
        setPage(null, null);
        float plainLethal = swing(sword, zombie);
        setPage(com.ascension.combat.api.rune.RunePath.REAVER, "predator");
        float predator = swing(sword, zombie);
        expectNear("Predator adds 0.4% damage for each of 50 Lethality (+20%)", predator, plainLethal * 1.2f);
        double lethalityBefore = standIn.getAttributeValue(CombatAttributes.LETHALITY);
        Zombie victim = EntityType.ZOMBIE.create(level);
        victim.moveTo(standIn.getX() - 2.0, standIn.getY(), standIn.getZ());
        level.addFreshEntity(victim);
        victim.hurt(level.damageSources().playerAttack(standIn), 100000.0f);
        expectNear("a kill gives Predator 4 Lethality", (float) (standIn.getAttributeValue(CombatAttributes.LETHALITY) - lethalityBefore), 4.0f);
        standIn.removeData(com.ascension.combat.internal.rune.RuneAttachments.PREDATOR.get());
        standIn.getAttribute(CombatAttributes.LETHALITY).removeModifier(lethalityId);
        standIn.getAttribute(CombatAttributes.LETHALITY).removeModifier(
                ResourceLocation.fromNamespaceAndPath("ascension_combat", "rune/predator_lethality"));

        // ---- Overheal
        setPage(com.ascension.combat.api.rune.RunePath.BULWARK, "overheal");
        float max = standIn.getMaxHealth();
        standIn.setAbsorptionAmount(0.0f);
        standIn.setHealth(max);
        standIn.heal(5.0f);
        expectNear("Overheal turns a heal at full health into a shield", standIn.getAbsorptionAmount(), 5.0f);
        standIn.heal(50.0f);
        expectNear("and the shield stops at 40% of maximum health", standIn.getAbsorptionAmount(), max * 0.4f);
        standIn.setAbsorptionAmount(0.0f);
        standIn.setHealth(max - 10.0f);
        standIn.heal(4.0f);
        expectNear("a heal that fills missing health adds 30% of it as a shield", standIn.getAbsorptionAmount(), 1.2f);
        standIn.setAbsorptionAmount(0.0f);

        // ---- Arc: three hits charge it, then every hit throws four strikes
        setPage(com.ascension.combat.api.rune.RunePath.AETHERWRIGHT, "arc");
        standIn.removeData(com.ascension.combat.internal.rune.RuneAttachments.ARC.get());
        zombie.setTarget(standIn);
        ResourceLocation mpId = ResourceLocation.fromNamespaceAndPath("ascension_combat", "damage_checks_mp");
        standIn.getAttribute(CombatAttributes.MAGIC_POWER).addTransientModifier(new AttributeModifier(mpId, 20.0, AttributeModifier.Operation.ADD_VALUE));
        // One strike with 20 Magic Power: 0.8 + 5.5% of it.
        float strike = 0.8f + 0.055f * 20.0f;
        float through = (float) MagicDamage.passThrough(zombie, standIn);
        // The world spawns mobs of its own; one wandering within the bolt's radius would take a strike and skew the shares.
        for (net.minecraft.world.entity.LivingEntity stray : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                zombie.getBoundingBox().inflate(16.0), e -> e != zombie && e != second && e != standIn)) {
            stray.discard();
        }
        connection.forget();
        float armed = swing(sword, zombie);
        swing(sword, zombie);
        swing(sword, zombie);
        expect("three hits charge the weapon", standIn.getData(com.ascension.combat.internal.rune.RuneAttachments.ARC.get()).charged(), true);
        var arcs = connection.sent(com.ascension.combat.internal.net.ArcPayload.class);
        expect("which everyone near is told once " + arcs, arcs.size() == 1 && arcs.get(0).strikes() == 1 && arcs.get(0).targets().isEmpty(), true);
        connection.forget();
        float bolt = swing(sword, zombie);
        arcs = connection.sent(com.ascension.combat.internal.net.ArcPayload.class);
        expect("a bolt is one message with whom it struck " + arcs,
                arcs.size() == 1 && arcs.get(0).strikes() == 4 && arcs.get(0).targets().equals(List.of(zombie.getId())), true);
        float loneExtra = strike * (1.0f + 0.7f + 0.49f + 0.343f) * through;
        expectNear("with a lone enemy the bolt strikes it four times (100%, 70%, 49%, 34% of 0.8 + 5.5% of Magic Power)",
                bolt - armed, loneExtra);
        standIn.removeData(com.ascension.combat.internal.rune.RuneAttachments.ARC.get());
        standIn.getData(com.ascension.combat.internal.rune.RuneAttachments.ARC.get()).charge();
        second.moveTo(standIn.getX() + 3.0, standIn.getY(), standIn.getZ());
        second.setHealth(second.getMaxHealth());
        second.invulnerableTime = 0;
        float secondBefore = second.getHealth();
        connection.forget();
        float twoTargets = swing(sword, zombie);
        arcs = connection.sent(com.ascension.combat.internal.net.ArcPayload.class);
        expect("and one through two names both, in turn " + arcs,
                arcs.size() == 1 && arcs.get(0).targets().equals(List.of(zombie.getId(), second.getId())), true);
        float pairShare = strike * 1.7f * through;
        expectNear("with two enemies the first takes 1.7 strikes' worth", twoTargets - armed, pairShare);
        expectNear("and the second takes the same", secondBefore - second.getHealth(),
                pairShare * (float) (MagicDamage.passThrough(second, standIn) / through));

        standIn.getAttribute(CombatAttributes.MAGIC_POWER).removeModifier(mpId);

        // ---- Attunement: 40% of Attack Damage counts as Magic Power as well, on the stat itself
        setPage(com.ascension.combat.api.rune.RunePath.AETHERWRIGHT, null, "attunement");
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
        tickStandIn();
        tickStandIn();
        expectNear("Attunement turns 40% of Attack Damage into Magic Power", (float) standIn.getAttributeValue(CombatAttributes.MAGIC_POWER),
                0.4f * (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE));
        setPage(null, null);
        tickStandIn();
        expectNear("and takes it back with the rune", (float) standIn.getAttributeValue(CombatAttributes.MAGIC_POWER), 0.0f);

        // ---- A strike inside invulnerability frames still does its whole damage, and gives the frames back
        zombie.setHealth(zombie.getMaxHealth());
        zombie.invulnerableTime = 0;
        standIn.attack(zombie);
        int frames = zombie.invulnerableTime;
        float before = zombie.getHealth();
        MagicDamage.applyStrike(zombie, level.damageSources().indirectMagic(standIn, standIn), 40.0f);
        expectNear("a strike straight after a sword hit does its whole damage", before - zombie.getHealth(), 40.0f * through);
        expectCount("and the sword hit's frames are as they were", zombie.invulnerableTime, frames);

        standIn.getAttribute(Attributes.ATTACK_SPEED).removeModifier(swingId);
        setPage(null, null);
        zombie.discard();
        second.discard();

        checkCloudstep(level);
        checkVeinBreaker(level);
    }

    /** A page with a primary path, a keystone and some minors of that path; a null path is an empty page. */
    private static void setPage(com.ascension.combat.api.rune.RunePath path, String keystone, String... minors) {
        com.ascension.combat.internal.rune.RunePage page = path == null ? com.ascension.combat.internal.rune.RunePage.EMPTY
                : new com.ascension.combat.internal.rune.RunePage(java.util.Optional.of(path),
                        keystone == null ? java.util.Optional.empty() : java.util.Optional.of(com.ascension.combat.internal.rune.Runes.id(keystone)),
                        java.util.Arrays.stream(minors).map(com.ascension.combat.internal.rune.Runes::id).toList(),
                        java.util.Optional.empty(), List.of(), List.of());
        setPage(page);
    }

    private static void setPage(com.ascension.combat.internal.rune.RunePage page) {
        standIn.getData(com.ascension.combat.internal.CombatAttachments.RUNE_PAGE).set(page);
        com.ascension.combat.internal.rune.RuneModifiers.refresh(standIn);
        tickStandIn();
    }

    /**
     * Cloudstep (the client's jump is not here; the server's score is): the extra jump is spent once, an Elytra forbids it, landing from
     * it gives +20% move speed and +10% on everything the player deals, and taking the rune off the page ends both. All inside one
     * server tick, so the clock does not move: the fade and the ten-second rest are {@code CloudstepStateTest}'s.
     */
    private static void checkCloudstep(ServerLevel level) {
        log("--- Cloudstep");
        com.ascension.combat.internal.rune.aetherwright.CloudstepState state =
                standIn.getData(com.ascension.combat.internal.rune.RuneAttachments.CLOUDSTEP.get());
        ResourceLocation speedId = com.ascension.combat.internal.rune.Runes.id("rune/cloudstep_move_speed");
        Zombie target = EntityType.ZOMBIE.create(level);
        target.moveTo(standIn.getX() + 1.0, standIn.getY(), standIn.getZ());
        level.addFreshEntity(target);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0);
        target.getAttribute(CombatAttributes.ARMOR).setBaseValue(0.0);

        setPage(com.ascension.combat.internal.rune.RunePage.EMPTY.withWorld(com.ascension.combat.internal.rune.Runes.id("cloudstep")));
        expectNear("with the rune, the ground jump is the push that clears 2 blocks",
                (float) standIn.getAttributeValue(Attributes.JUMP_STRENGTH), (float) com.ascension.combat.internal.rune.aetherwright.JumpPhysics.pushToClear(2.0));
        expectNear("and a fall hurts 3 blocks later (6 instead of 3)", (float) standIn.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), 6.0f);

        standIn.setOnGround(false);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.ELYTRA));
        com.ascension.combat.internal.rune.aetherwright.CloudstepEffects.jump(standIn);
        expect("with an Elytra on, the jump is not taken", state.jumped(), false);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);

        standIn.setOnGround(true);
        com.ascension.combat.internal.rune.aetherwright.CloudstepEffects.jump(standIn);
        expect("on the ground there is nothing to double", state.jumped(), false);

        standIn.setOnGround(false);
        com.ascension.combat.internal.rune.aetherwright.CloudstepEffects.jump(standIn);
        expect("in the air, with the rune, the extra jump is taken", state.jumped(), true);
        expect("nothing is earned until landing", state.active(level.getGameTime()), false);

        standIn.setOnGround(true);
        tickStandIn();
        expect("landing from it opens the window", state.active(level.getGameTime()), true);
        expect("and gives the airtime's jump back", state.jumped(), false);
        net.minecraft.world.entity.ai.attributes.AttributeModifier speed = standIn.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(speedId);
        expect("the speed modifier is on", speed != null, true);
        if (speed != null) {
            expectNear("it is 20% of base speed at the start", (float) speed.amount(), 0.2f);
        }
        // A swing's size depends on what earlier checks left on the stand-in (1.5, 2.5, 4.0 and 6.2 were all seen for one sword), so the
        // multiplier is read off a hit of a fixed size from the player, with the rune on the page and then off it.
        float boosted = dealtBy(level, target, 100.0f);

        setPage(null, null);
        expect("taking the rune off the page ends the bonus", state.active(level.getGameTime()), false);
        expect("and takes the speed off", standIn.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(speedId) == null, true);
        expectNear("without the rune the jump is the game's own", (float) standIn.getAttributeValue(Attributes.JUMP_STRENGTH), 0.42f);
        expectNear("and falls hurt from 3 blocks again", (float) standIn.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), 3.0f);
        float plain = dealtBy(level, target, 100.0f);
        expectNear("everything the player deals is 10% more while it runs", boosted, plain * 1.1f);
        expectNear("and is plain again once the rune is off the page", dealtBy(level, target, 100.0f), plain);
        target.discard();
    }

    /** What a hit of {@code amount} from the stand-in does to {@code target} (from full health, past invulnerability), after everything that touches it. */
    private static float dealtBy(ServerLevel level, LivingEntity target, float amount) {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(level.damageSources().playerAttack(standIn), amount);
        return before - target.getHealth();
    }

    private static void checkVeinBreaker(ServerLevel level) {
        setPage(com.ascension.combat.internal.rune.RunePage.EMPTY.withWorld(com.ascension.combat.internal.rune.Runes.id("vein_breaker")));
        net.minecraft.core.BlockPos origin = net.minecraft.core.BlockPos.containing(standIn.getX() + 8.0, standIn.getY() + 2.0, standIn.getZ());
        List<net.minecraft.core.BlockPos> vein = new java.util.ArrayList<>();
        for (int x = 0; x < 6; x++) {
            for (int y = 0; y < 2; y++) {
                net.minecraft.core.BlockPos pos = origin.offset(x, y, 0);
                vein.add(pos);
                level.setBlock(pos, (x < 3 ? net.minecraft.world.level.block.Blocks.IRON_ORE
                        : net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE).defaultBlockState(), 3);
            }
        }
        ItemStack pickaxe = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        standIn.setShiftKeyDown(true);
        boolean broken = standIn.gameMode.destroyBlock(origin);
        long left = vein.stream().filter(pos -> !level.getBlockState(pos).isAir()).count();
        log("Vein Breaker: first block " + broken + ", ore left " + left + " of " + vein.size() + ", tool wear " + pickaxe.getDamageValue());
        expectCount("Vein Breaker takes the whole vein, across stone and deepslate", (int) left, 0);
        expect("and the pickaxe took about half the wear of twelve blocks (got " + pickaxe.getDamageValue() + ")",
                pickaxe.getDamageValue() >= 5 && pickaxe.getDamageValue() <= 9, true);
        long near = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, standIn.getBoundingBox().inflate(2.0)).size();
        expect("the drops flew to the player (" + near + " item stacks beside them)", near >= 1, true);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, standIn.getBoundingBox().inflate(40.0))
                .forEach(Entity::discard);
        standIn.setShiftKeyDown(false);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        setPage(null, null);
    }

    /** Two attacks by the stand-in in the same tick: the first at {@code aimed}, then one at {@code extra}. Returns what each lost. */
    private static float[] sweepPair(ItemStack weapon, Zombie aimed, Zombie extra) {
        standIn.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        tickStandIn();
        aimed.setHealth(aimed.getMaxHealth());
        extra.setHealth(extra.getMaxHealth());
        aimed.invulnerableTime = 0;
        extra.invulnerableTime = 0;
        float aimedBefore = aimed.getHealth();
        float extraBefore = extra.getHealth();
        standIn.attack(aimed);
        standIn.attack(extra);
        return new float[] {aimedBefore - aimed.getHealth(), extraBefore - extra.getHealth()};
    }

    /** One full-strength swing of {@code weapon} by the stand-in player at {@code target}, and how much health the target lost. */
    private static float swing(ItemStack weapon, LivingEntity target) {
        standIn.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        tickStandIn();
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        float before = target.getHealth();
        standIn.attack(target);
        return before - target.getHealth();
    }

    private static boolean supports(net.minecraft.core.HolderLookup.RegistryLookup<net.minecraft.world.item.enchantment.Enchantment> enchantments,
                                    ItemStack stack, String namespace, String path) {
        return enchantments.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT,
                ResourceLocation.fromNamespaceAndPath(namespace, path))).value().isSupportedItem(stack);
    }

    /** At the weapon's own Attack Damage it swings at about 2.3 a second: slow and heavy, not the 4.3 it used to. */
    private static void checkEndlessHungerBase() {
        tickStandIn();
        double speed = standIn.getAttributeValue(Attributes.ATTACK_SPEED);
        double damage = standIn.getAttributeValue(Attributes.ATTACK_DAMAGE);
        expect("Endless Hunger on its own swings at 2 to 2.6 a second (got " + String.format("%.2f", speed)
                + " at " + String.format("%.1f", damage) + " Attack Damage)", speed >= 2.0 && speed <= 2.6, true);
        expect("and hits for an Attack Damage of 24 (got " + String.format("%.1f", damage) + ")", Math.abs(damage - 24.0) < 0.5, true);
    }

    /**
     * The item audit's fixes of 2026-10-23 (docs/progression/item-audit.md): a bow and a crossbow carry Attack Damage and, like the legendary
     * bows, are swung at one a second so that hitting with one is no way round its arrows; Cataclysm's armour smithed from a netherite piece is at
     * least that piece in Armor, Magic Resist and Health; its boss weapons carry the raised damage at the speed the mod gave each; and the three
     * abilities that dealt physical damage are magic by their entity.
     */
    private static void checkItemAudit(ServerLevel level) {
        log("--- the item audit's fixes");
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        // The stand-in took growth nodes earlier in the run, one of them a share of Attack Speed, so a speed is read against a bare hand's 4.
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        tickStandIn();
        float speedFactor = (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED) / 4.0f;

        record Bow(String name, net.minecraft.world.item.Item item, float attackDamage) {
        }
        for (Bow bow : List.of(
                new Bow("the bow", net.minecraft.world.item.Items.BOW, 6.0f),
                new Bow("the crossbow", net.minecraft.world.item.Items.CROSSBOW, 5.0f),
                new Bow("Mortal Reminder", CombatContent.MORTAL_REMINDER.get(), 24.5f),
                new Bow("Heartwood of Pallas", CombatContent.HEARTWOOD_OF_PALLAS.get(), 21.0f),
                new Bow("Galeforce", CombatContent.GALEFORCE.get(), 23.0f))) {
            standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bow.item()));
            tickStandIn();
            expectNear(bow.name() + " carries " + bow.attackDamage() + " Attack Damage (a bare hand's 1 and its stat)",
                    (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), bow.attackDamage());
            expectNear(bow.name() + " is swung at 1 a second, so a blow with it is slow", (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED),
                    speedFactor);
        }
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        if (!ModList.get().isLoaded("cataclysm")) {
            log("SKIP Cataclysm is not loaded");
            return;
        }

        // Armour: each upgrade is at least the netherite piece it is made from, in all three stats.
        record Piece(net.minecraft.world.entity.EquipmentSlot slot, String netherite, List<String> upgrades) {
        }
        for (Piece piece : List.of(
                new Piece(net.minecraft.world.entity.EquipmentSlot.HEAD, "minecraft:netherite_helmet",
                        List.of("cataclysm:ignitium_helmet", "cataclysm:cursium_helmet", "cataclysm:monstrous_helm")),
                new Piece(net.minecraft.world.entity.EquipmentSlot.CHEST, "minecraft:netherite_chestplate",
                        List.of("cataclysm:ignitium_chestplate", "cataclysm:ignitium_elytra_chestplate", "cataclysm:cursium_chestplate")),
                new Piece(net.minecraft.world.entity.EquipmentSlot.LEGS, "minecraft:netherite_leggings",
                        List.of("cataclysm:ignitium_leggings", "cataclysm:cursium_leggings")),
                new Piece(net.minecraft.world.entity.EquipmentSlot.FEET, "minecraft:netherite_boots",
                        List.of("cataclysm:ignitium_boots", "cataclysm:cursium_boots")))) {
            float[] base = worn(piece.slot(), piece.netherite());
            for (String upgrade : piece.upgrades()) {
                float[] stats = worn(piece.slot(), upgrade);
                expect(upgrade + " (" + stats[0] + " / " + stats[1] + " / " + stats[2] + ") is at least " + piece.netherite() + " ("
                                + base[0] + " / " + base[1] + " / " + base[2] + ") in Armor, Magic Resist and Health",
                        stats[0] >= base[0] && stats[1] >= base[1] && stats[2] >= base[2], true);
            }
            standIn.setItemSlot(piece.slot(), ItemStack.EMPTY);
        }
        tickStandIn();

        // Weapons: the raised damage at the speed the mod gave each.
        record Weapon(String id, float damage, float speed) {
        }
        for (Weapon weapon : List.of(
                new Weapon("infernal_forge", 22.0f, 1.0f), new Weapon("astrape", 15.5f, 1.4f), new Weapon("ceraunus", 31.0f, 0.7f),
                new Weapon("soul_render", 20.5f, 1.05f), new Weapon("the_incinerator", 15.5f, 1.4f), new Weapon("the_annihilator", 13.5f, 1.6f),
                new Weapon("meat_shredder", 15.5f, 1.4f), new Weapon("ancient_spear", 15.5f, 1.4f), new Weapon("tidal_claws", 13.5f, 1.6f),
                new Weapon("gauntlet_of_guard", 13.5f, 1.6f), new Weapon("brontes", 24.5f, 1.0f), new Weapon("void_forge", 24.5f, 1.0f),
                new Weapon("the_immolator", 15.5f, 1.6f), new Weapon("gauntlet_of_bulwark", 15.5f, 1.6f),
                new Weapon("gauntlet_of_maelstrom", 15.5f, 1.6f))) {
            net.minecraft.world.item.Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cataclysm", weapon.id()));
            standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            tickStandIn();
            float seconds = 1000.0f / (weapon.damage() * weapon.speed() * (float) Math.pow(0.5, 1.5));
            expectNear(weapon.id() + " hits for " + weapon.damage() + " (" + Math.round(seconds) + " s of plain hits to kill the standard boss)",
                    (float) standIn.getAttributeValue(Attributes.ATTACK_DAMAGE), weapon.damage());
            expectNear(weapon.id() + " keeps the attack speed the mod gave it", (float) standIn.getAttributeValue(Attributes.ATTACK_SPEED),
                    weapon.speed() * speedFactor);
            expect(weapon.id() + " takes more than twice as long as the slowest legendary (" + Math.round(seconds) + " s against 54)",
                    seconds > 2.0f * 54.0f, true);
        }
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        // The abilities of Ceraunus, Tidal Claws and the Ancient Spear were physical hits from a generic projectile type.
        for (String id : List.of("wave", "tidal_tentacle", "sandstorm_projectile")) {
            ResourceLocation entityId = ResourceLocation.fromNamespaceAndPath("cataclysm", id);
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
                fail("cataclysm:" + id + " is not an entity");
                continue;
            }
            expect("cataclysm:" + id + " is in the magic-attack list", BuiltInRegistries.ENTITY_TYPE.get(entityId).is(DamageKinds.MAGIC_ATTACK), true);
        }
    }

    /**
     * What Heartwood of Pallas tells the clients (docs/progression/combat-spectacle.md section 7), and that its damage is still what the item
     * says: ordinary arrows add one stack each, a held draw makes the next arrow a Hunt, the Hunt spends the stacks for 2% of the missing
     * health each, and one that lands in the world says so and spends nothing.
     */
    private static void checkHeartwood(ServerLevel level) {
        log("--- Heartwood of Pallas, as the clients are told it");
        setPage(null, null); // an earlier part's runes would add their own damage to some of these arrows and not to others
        ItemStack bow = new ItemStack(CombatContent.HEARTWOOD_OF_PALLAS.get());
        standIn.setItemInHand(InteractionHand.MAIN_HAND, bow);
        standIn.getInventory().add(new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
        tickStandIn();
        Zombie target = EntityType.ZOMBIE.create(level);
        target.setNoAi(true);
        target.moveTo(standIn.getX() + 3.0, standIn.getY(), standIn.getZ());
        level.addFreshEntity(target);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        target.setHealth(500.0f);
        float magic = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(target.getAttributeValue(CombatAttributes.MAGIC_RESIST));

        connection.forget();
        for (int i = 0; i < 5; i++) {
            strike(level, target, loose(level, bow, 20));
        }
        // Straight to the listeners that send: a stand-in's connection may not be tracking the target, so the stacks are read from it too.
        expectCount("five arrows leave five stacks", target.getData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CORRUPTION).stacks(), 5);
        expectCount("and none of them was a Hunt", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_LOOSE).size(), 0);
        var stacks = cues(com.ascension.combat.internal.spectacle.SpectacleCue.CORRUPTION);
        expectCount("each stack is told once", stacks.size(), 5);
        if (!stacks.isEmpty()) {
            expectCount("and the last says five", stacks.get(stacks.size() - 1).count(), 5);
        }

        connection.forget();
        var hunt = loose(level, bow, 35);
        expectCount("a draw of 35 ticks looses a Hunt, told once", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_LOOSE).size(), 1);
        target.setHealth(500.0f);
        float ordinary = strikeWithout(level, target, bow);
        target.setHealth(500.0f);
        float dealt = strike(level, target, hunt);
        log("an ordinary arrow took " + ordinary + ", the Hunt " + dealt + "; Magic Resist lets " + magic + " through");
        // World difficulty changes a mob's Max Health, so what is missing is read, not assumed. The ordinary arrow just above added a sixth stack.
        float missing = target.getMaxHealth() - 500.0f;
        expectNear("the Hunt adds 2% of the missing health for each of six stacks, after Magic Resist", dealt - ordinary, missing * 0.12f * magic);
        expectCount("and spends them all", target.getData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CORRUPTION).stacks(), 0);
        var hits = cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_HIT);
        expectCount("the hit is told once", hits.size(), 1);
        if (!hits.isEmpty()) {
            expectCount("with the six stacks it spent", hits.get(0).count(), 6);
            expectNear("and the share of the target's health it took", hits.get(0).strength() * target.getMaxHealth(), missing * 0.12f * magic);
        }

        connection.forget();
        loose(level, bow, 35);
        expectCount("a second held draw inside the rest is an ordinary arrow", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_LOOSE).size(), 0);
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
        var stray = loose(level, bow, 35);
        net.neoforged.neoforge.event.EventHooks.onProjectileImpact(stray, new net.minecraft.world.phys.BlockHitResult(
                stray.position(), net.minecraft.core.Direction.UP, stray.blockPosition(), false));
        expectCount("a Hunt that lands in the world is told once", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_MISS).size(), 1);

        target.discard();
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.getInventory().clearContent();
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
    }

    /**
     * Hunt goes through a line of mobs, each paying for their own stacks once, and is worth no more against one boss than it was. The arrows
     * here really fly: high in the air, one server tick after another.
     */
    private static void checkHuntPierces(ServerLevel level) {
        log("--- Hunt pierces");
        setPage(null, null);
        net.minecraft.world.phys.Vec3 home = standIn.position();
        standIn.moveTo(home.x, 220.0, home.z, 0.0f, 0.0f);
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
        ItemStack bow = new ItemStack(CombatContent.HEARTWOOD_OF_PALLAS.get());
        standIn.setItemInHand(InteractionHand.MAIN_HAND, bow);
        standIn.getInventory().add(new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
        tickStandIn();

        int[] stacks = {2, 0, 5};
        List<LivingEntity> line = new java.util.ArrayList<>();
        for (int i = 0; i < stacks.length; i++) {
            line.add(target(level, EntityType.ZOMBIE.create(level), 4.0 + 3.0 * i, stacks[i], 0.5f));
        }
        float missing = line.get(0).getMaxHealth() * 0.5f;
        connection.forget();
        float[] lost = fly(loose(level, bow, 35), line);
        log("three zombies in a line lost " + lost[0] + ", " + lost[1] + " and " + lost[2] + " of " + line.get(0).getMaxHealth());
        expect("a Hunt strikes all three", lost[0] > 0.0f && lost[1] > 0.0f && lost[2] > 0.0f, true);
        expectNear("the first pays for its own 2 stacks", lost[0] - lost[1], missing * 0.04f);
        expectNear("the third pays for its own 5", lost[2] - lost[1], missing * 0.10f);
        expectCount("each hit that spends stacks is told once", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_HIT).size(), 2);
        lost = fly(loose(level, bow, 20), line);
        expect("an ordinary arrow still stops in the first", lost[0] > 0.0f && lost[1] == 0.0f && lost[2] == 0.0f, true);
        line.forEach(net.minecraft.world.entity.Entity::discard);

        // One boss: the whole flight through its body is one hit, worth the ordinary arrow and its stacks, no more.
        for (EntityType<? extends LivingEntity> type : List.of(EntityType.WITHER, EntityType.WARDEN)) {
            String name = type.getDescription().getString();
            standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
            LivingEntity boss = target(level, type.create(level), 5.0, 0, 0.6f);
            float ordinary = fly(loose(level, bow, 20), List.of(boss))[0];
            boss.setHealth(boss.getMaxHealth() * 0.6f);
            stack(level, boss, 9); // and the ordinary arrow's own: ten
            float magic = (float) com.ascension.combat.internal.mechanics.DefenseFormula.multiplier(boss.getAttributeValue(CombatAttributes.MAGIC_RESIST));
            connection.forget();
            float hunted = fly(loose(level, bow, 35), List.of(boss))[0];
            log(name + ": an ordinary arrow took " + ordinary + ", a Hunt on ten stacks " + hunted + " of " + boss.getMaxHealth());
            expectNear("a Hunt through the " + name + " is worth one hit: the arrow and 20% of the missing health after Magic Resist", hunted,
                    ordinary + boss.getMaxHealth() * 0.4f * 0.2f * magic);
            expectCount("told once", cues(com.ascension.combat.internal.spectacle.SpectacleCue.HUNT_HIT).size(), 1);
            if (type == EntityType.WITHER) {
                boss.setHealth(boss.getMaxHealth() * 0.4f);
                log("below half its health the Wither loses " + fly(loose(level, bow, 20), List.of(boss))[0] + " to an arrow (the game's own rule)");
            }
            boss.discard();
        }

        // A boss made of parts: the arrow may meet several, and only the first counts.
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
        var dragon = EntityType.ENDER_DRAGON.create(level);
        var arrow = loose(level, bow, 35);
        var parts = dragon.getSubEntities();
        expect("the Dragon's first part is struck", net.neoforged.neoforge.event.EventHooks.onProjectileImpact(arrow,
                new net.minecraft.world.phys.EntityHitResult(parts[2])), false);
        expect("and no other part of it by the same arrow", net.neoforged.neoforge.event.EventHooks.onProjectileImpact(arrow,
                new net.minecraft.world.phys.EntityHitResult(parts[0])), true);
        arrow.discard();

        standIn.moveTo(home);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.getInventory().clearContent();
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN);
    }

    /** A mob that hangs still in front of the stand-in, this far away, with this many stacks and this share of its health left. */
    private static LivingEntity target(ServerLevel level, LivingEntity mob, double away, int stacks, float healthLeft) {
        ((net.minecraft.world.entity.Mob) mob).setNoAi(true);
        mob.setNoGravity(true);
        mob.moveTo(standIn.getX(), standIn.getY(), standIn.getZ() + away, 180.0f, 0.0f);
        level.addFreshEntity(mob);
        if (mob instanceof Zombie) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        }
        mob.setHealth(mob.getMaxHealth() * healthLeft);
        stack(level, mob, stacks);
        return mob;
    }

    private static void stack(ServerLevel level, LivingEntity mob, int stacks) {
        for (int i = 0; i < stacks; i++) {
            mob.getData(com.ascension.combat.internal.CombatAttachments.HEARTWOOD_CORRUPTION).refresh(Integer.MAX_VALUE, level.getGameTime() + 100L);
        }
    }

    /** Lets an arrow fly straight ahead for eight ticks, and says what each of these lost to it. */
    private static float[] fly(net.minecraft.world.entity.projectile.AbstractArrow arrow, List<LivingEntity> mobs) {
        float[] lost = new float[mobs.size()];
        for (int i = 0; i < lost.length; i++) {
            mobs.get(i).invulnerableTime = 0;
            lost[i] = mobs.get(i).getHealth();
        }
        arrow.setCritArrow(false); // a critical arrow's extra damage is random
        arrow.setDeltaMovement(0.0, 0.0, 3.0);
        for (int tick = 0; tick < 8 && !arrow.isRemoved(); tick++) {
            arrow.tick();
        }
        arrow.discard();
        for (int i = 0; i < lost.length; i++) {
            lost[i] -= mobs.get(i).getHealth();
        }
        return lost;
    }

    private static List<com.ascension.combat.internal.net.SpectaclePayload> cues(com.ascension.combat.internal.spectacle.SpectacleCue cue) {
        return connection.sent(com.ascension.combat.internal.net.SpectaclePayload.class).stream().filter(p -> p.cue() == cue).toList();
    }

    /** Draws the bow for this many ticks through the game's own release, and hands back the arrow it made, stopped where it is. */
    private static net.minecraft.world.entity.projectile.AbstractArrow loose(ServerLevel level, ItemStack bow, int ticks) {
        bow.getItem().releaseUsing(bow, level, standIn, bow.getUseDuration(standIn) - ticks);
        var arrows = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, standIn.getBoundingBox().inflate(4.0),
                a -> a.getOwner() == standIn && a.tickCount == 0 && !a.isNoGravity());
        var arrow = arrows.get(arrows.size() - 1);
        arrow.setNoGravity(true);
        return arrow;
    }

    /** Hits with that arrow, as the game does when one lands, and says what it cost the target. */
    private static float strike(ServerLevel level, LivingEntity target, net.minecraft.world.entity.projectile.AbstractArrow arrow) {
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(level.damageSources().arrow(arrow, standIn), 6.0f);
        arrow.discard();
        return before - target.getHealth();
    }

    private static float strikeWithout(ServerLevel level, LivingEntity target, ItemStack bow) {
        return strike(level, target, loose(level, bow, 20));
    }

    /**
     * The ability keys (Sanchit, 2026-10-23: one key that fired every worn active at once "does not sound right"). A stand-in wearing
     * Gargoyle Stoneplate, Rocketbelt and Zonia's Hourglass presses each key in turn, through the server's own entry point for the
     * packet, and only that place's item goes on cooldown. Galeforce's key with nothing to fire does nothing and throws nothing.
     */
    private static void checkAbilityKeys() {
        log("--- the ability keys");
        var chest = CombatContent.GARGOYLE_STONEPLATE.get();
        var legs = CombatContent.ROCKETBELT.get();
        var hourglass = CombatContent.ZONIAS_HOURGLASS.get();
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(chest));
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(legs));
        standIn.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(hourglass));
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        tickStandIn();
        for (var item : List.of(chest, legs, hourglass)) {
            standIn.getCooldowns().removeCooldown(item);
        }

        var cooldowns = standIn.getCooldowns();
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.CHEST);
        expect("the chest key fires Gargoyle Stoneplate", cooldowns.isOnCooldown(chest), true);
        expect("the chest key leaves the Rocketbelt alone", cooldowns.isOnCooldown(legs), false);
        expect("the chest key leaves Zonia's Hourglass alone", cooldowns.isOnCooldown(hourglass), false);

        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.LEGS);
        expect("the legs key fires the Rocketbelt", cooldowns.isOnCooldown(legs), true);
        expect("the legs key leaves Zonia's Hourglass alone", cooldowns.isOnCooldown(hourglass), false);

        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.OFF_HAND);
        expect("the off-hand key fires Zonia's Hourglass", cooldowns.isOnCooldown(hourglass), true);

        checkDash(standIn.serverLevel());

        // A key pressed with nothing to fire, and a number no slot has, do nothing.
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.HELD);
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, null);
        expect("a number no slot has is no slot", com.ascension.combat.internal.net.AbilitySlot.byOrdinal(9) == null, true);

        for (var item : List.of(chest, legs, hourglass)) {
            cooldowns.removeCooldown(item);
        }
        // Leave nothing behind: the stand-in is saved with the world, and stasis would save it invulnerable.
        standIn.getData(com.ascension.combat.internal.CombatAttachments.ZONIAS_HOURGLASS_STASIS).clear();
        com.ascension.combat.internal.mechanics.Stasis.exit(standIn);
        standIn.setAbsorptionAmount(0.0f);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, ItemStack.EMPTY);
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    /** What the server decides about a dash; the moving is the client's, and {@code client.dev.DashChecks} tries that. */
    private static void checkDash(ServerLevel level) {
        double whole = 0.0;
        for (int tick = 0; tick < com.ascension.combat.internal.mechanics.Dash.TICKS; tick++) {
            whole += com.ascension.combat.internal.mechanics.Dash.share(tick);
        }
        expect("a dash's ticks add up to the whole way", Math.abs(whole - 1.0) < 1.0e-9, true);
        var bow = CombatContent.GALEFORCE.get();
        var cooldown = standIn.getData(com.ascension.combat.internal.CombatAttachments.GALEFORCE_COOLDOWN);
        var moved = new int[1];
        com.ascension.combat.internal.mechanics.Movements.addObserver(player -> moved[0]++);
        ItemStack before = standIn.getMainHandItem();
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bow));
        standIn.getInventory().add(new ItemStack(net.minecraft.world.item.Items.ARROW, 4));
        cooldown.clear();

        // The key before this one was Zonia's: they are still held in gold.
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.HELD);
        expect("no dash out of stasis", com.ascension.combat.internal.mechanics.Stasis.holds(standIn) && moved[0] == 0, true);
        standIn.getData(com.ascension.combat.internal.CombatAttachments.ZONIAS_HOURGLASS_STASIS).clear();
        com.ascension.combat.internal.mechanics.Stasis.exit(standIn);

        var boat = EntityType.BOAT.create(level);
        boat.moveTo(standIn.position());
        level.addFreshEntity(boat);
        standIn.startRiding(boat, true);
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.HELD);
        expect("no dash from a boat, and no cooldown spent on it", standIn.isPassenger() && !com.ascension.combat.internal.mechanics.Stasis.holds(standIn) && moved[0] == 0 && !cooldown.isActive(level.getGameTime()), true);
        standIn.stopRiding();
        boat.discard();

        var from = standIn.position();
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.HELD);
        expectCount("the runes that count a dash hear of Galeforce's", moved[0], 1);
        expect("the server moves nobody itself", standIn.position().equals(from), true);
        expect("the cooldown runs", cooldown.isActive(level.getGameTime()), true);
        cooldown.clear();
        standIn.getInventory().clearOrCountMatchingItems(stack -> stack.is(net.minecraft.world.item.Items.ARROW), -1, standIn.inventoryMenu.getCraftSlots());
        standIn.setItemInHand(InteractionHand.MAIN_HAND, before);
    }

    /**
     * Stasis (2026-12-23): caught where one stands, unable to walk, jump or be hurt, for three seconds; and somebody who leaves the game in the middle of
     * it is not saved invulnerable.
     */
    private static void checkStasis(ServerLevel level) {
        log("--- stasis");
        var hourglass = CombatContent.ZONIAS_HOURGLASS.get();
        standIn.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(hourglass));
        standIn.getCooldowns().removeCooldown(hourglass);
        tickStandIn();
        double jump = standIn.getAttributeValue(Attributes.JUMP_STRENGTH);
        double speed = standIn.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var before = standIn.position();
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.OFF_HAND);
        expect("stasis holds the player where they were", standIn.position().equals(before), true);
        expect("no walking in stasis", standIn.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0, true);
        expect("no jumping in stasis", standIn.getAttributeValue(Attributes.JUMP_STRENGTH) == 0.0, true);
        expect("no harm in stasis", hurtPlayer(level.damageSources().generic(), 10.0f) == 0.0f, true);
        checkNothingWorks(level, true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(standIn));
        expect("leaving the game lets go: not saved invulnerable", standIn.isInvulnerable() || standIn.isNoGravity(), false);
        expect("and walking and jumping are back", standIn.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed && standIn.getAttributeValue(Attributes.JUMP_STRENGTH) == jump, true);
        // Somebody saved that way before this was fixed is freed when they come back.
        standIn.setInvulnerable(true);
        standIn.setNoGravity(true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(standIn));
        expect("one saved invulnerable by the old stasis is freed", standIn.isInvulnerable() || standIn.isNoGravity(), false);
        checkNothingWorks(level, false);

        // A bow already drawn is let down, and does not fire, the moment stasis begins.
        standIn.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(hourglass));
        standIn.getCooldowns().removeCooldown(hourglass);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BOW));
        standIn.startUsingItem(InteractionHand.MAIN_HAND);
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.OFF_HAND);
        expect("a drawn bow is let down when stasis begins", standIn.isUsingItem(), false);
        standIn.getData(com.ascension.combat.internal.CombatAttachments.ZONIAS_HOURGLASS_STASIS).clear();
        com.ascension.combat.internal.mechanics.Stasis.exit(standIn);
        standIn.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        standIn.getCooldowns().removeCooldown(hourglass);

        // Guardian's Wing holds its wearer just as fast.
        ItemStack chest = standIn.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(CombatContent.GUARDIAN_WING.get()));
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.GUARDIAN_WING_COOLDOWN);
        tickStandIn();
        hurtPlayer(level.damageSources().generic(), 1.0e6f);
        expect("Guardian's Wing holds somebody who would have died", standIn.isAlive() && com.ascension.combat.internal.mechanics.Stasis.holds(standIn), true);
        checkNothingWorks(level, true);
        var speedNow = standIn.getAttribute(Attributes.MOVEMENT_SPEED);
        standIn.getAttributes().getAttributesToSync().clear();
        tickStandIn();
        expect("stasis is not written again every tick", com.ascension.combat.internal.mechanics.Stasis.holds(standIn) && speedNow.getValue() == 0.0
                && !standIn.getAttributes().getAttributesToSync().contains(speedNow), true);
        connection.forget();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(standIn, false));
        expect("somebody killed in stasis is told it is over when they come back",
                connection.sent(com.ascension.combat.internal.net.StasisSyncPayload.class).stream().anyMatch(told -> !told.active()), true);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(standIn));
        standIn.removeData(com.ascension.combat.internal.CombatAttachments.GUARDIAN_WING_COOLDOWN);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        standIn.setHealth(standIn.getMaxHealth());
    }

    /**
     * Everything a player can ask for, each asked the way the game asks it: in stasis nothing may happen ({@code held}), and out of it all of it must, or the
     * checks would prove nothing. Leaves the hands as they were.
     */
    private static void checkNothingWorks(ServerLevel level, boolean held) {
        String when = held ? "in stasis: " : "after it: ";
        var hand = InteractionHand.MAIN_HAND;
        ItemStack before = standIn.getMainHandItem();
        ItemStack off = standIn.getOffhandItem();
        var hands = standIn.gameMode;
        var at = standIn.blockPosition().offset(0, 0, 3); // clear of the pig, or nothing could be placed there anyway
        level.setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        Pig target = EntityType.PIG.create(level);
        target.moveTo(standIn.getX() + 1.5, standIn.getY(), standIn.getZ());
        target.setNoAi(true);
        target.setNoGravity(true);
        level.addFreshEntity(target);

        standIn.setItemInHand(hand, ItemStack.EMPTY);
        float health = target.getHealth();
        standIn.attack(target);
        expect(when + "a blow lands", target.getHealth() < health, !held);

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.LEAD));
        standIn.interactOn(target, hand);
        expect(when + "a lead goes on a pig", target.isLeashed(), !held);
        target.dropLeash(true, false);

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE));
        hands.useItem(standIn, level, standIn.getMainHandItem(), hand);
        expect(when + "eating starts", standIn.isUsingItem(), !held);
        standIn.stopUsingItem();

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.BOW));
        standIn.getInventory().add(new ItemStack(net.minecraft.world.item.Items.ARROW, 4));
        hands.useItem(standIn, level, standIn.getMainHandItem(), hand);
        expect(when + "a bow is drawn", standIn.isUsingItem(), !held);
        standIn.stopUsingItem();
        standIn.startUsingItem(hand);
        expect(when + "a bow is drawn by another mod's call", standIn.isUsingItem(), !held);
        standIn.stopUsingItem();
        standIn.getInventory().clearOrCountMatchingItems(stack -> stack.is(net.minecraft.world.item.Items.ARROW), -1, standIn.inventoryMenu.getCraftSlots());

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.SNOWBALL, 5));
        standIn.getCooldowns().removeCooldown(net.minecraft.world.item.Items.SNOWBALL);
        hands.useItem(standIn, level, standIn.getMainHandItem(), hand);
        expect(when + "a snowball is thrown", standIn.getMainHandItem().getCount() == 4, !held);

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.DIRT, 5));
        var face = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at.below()).add(0, 0.5, 0), net.minecraft.core.Direction.UP, at.below(), false);
        hands.useItemOn(standIn, level, standIn.getMainHandItem(), hand, face);
        expect(when + "a block is placed", level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.DIRT), !held);
        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        hands.destroyBlock(at);
        expect(when + "a block is broken", level.getBlockState(at).isAir(), !held);

        standIn.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        standIn.drop(false);
        expect(when + "one of three is dropped", standIn.getMainHandItem().getCount() == 2, !held);
        standIn.drop(true);
        expect(when + "the rest is dropped", standIn.getMainHandItem().isEmpty(), !held);
        int lying = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, standIn.getBoundingBox().inflate(6.0),
                item -> item.getItem().is(net.minecraft.world.item.Items.DIAMOND)).stream().mapToInt(item -> item.getItem().getCount()).sum();
        expect(when + "and nothing is lost or doubled", lying + standIn.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3, true);
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, standIn.getBoundingBox().inflate(6.0)).forEach(Entity::discard);
        standIn.getInventory().clearOrCountMatchingItems(stack -> stack.is(net.minecraft.world.item.Items.DIAMOND), -1, standIn.inventoryMenu.getCraftSlots());

        expect(when + "the hands are swapped", !net.neoforged.neoforge.common.CommonHooks.onLivingSwapHandItems(standIn).isCanceled(), !held);

        var chest = CombatContent.GARGOYLE_STONEPLATE.get();
        ItemStack worn = standIn.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(chest));
        standIn.getCooldowns().removeCooldown(chest);
        com.ascension.combat.internal.net.AbilityActivation.activate(standIn, com.ascension.combat.internal.net.AbilitySlot.CHEST);
        expect(when + "an ability key works", standIn.getCooldowns().isOnCooldown(chest), !held);
        standIn.getCooldowns().removeCooldown(chest);
        standIn.setAbsorptionAmount(0.0f);
        standIn.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, worn);

        target.discard();
        level.setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        standIn.setItemInHand(hand, before);
        standIn.setItemInHand(InteractionHand.OFF_HAND, off);
    }

    /** Puts one item on the stand-in in a slot and returns what it adds: Armor, Magic Resist, Max Health. */
    private static float[] worn(net.minecraft.world.entity.EquipmentSlot slot, String id) {
        standIn.setItemSlot(slot, ItemStack.EMPTY);
        tickStandIn();
        float armor = (float) standIn.getAttributeValue(CombatAttributes.ARMOR);
        float resist = (float) standIn.getAttributeValue(CombatAttributes.MAGIC_RESIST);
        float health = (float) standIn.getMaxHealth();
        standIn.setItemSlot(slot, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
        tickStandIn();
        return new float[] {(float) standIn.getAttributeValue(CombatAttributes.ARMOR) - armor,
                (float) standIn.getAttributeValue(CombatAttributes.MAGIC_RESIST) - resist, (float) standIn.getMaxHealth() - health};
    }

    /**
     * Ticks the stand-in player by hand. Its fake connection has no tick, and a player's own tick (gear changes, every
     * per-tick weapon effect) is driven from the connection, so without this nothing per-tick would ever run for it.
     */
    private static void tickStandIn() {
        for (int i = 0; i < 3; i++) {
            standIn.doTick();
        }
    }

    /** Hurts the stand-in player from full health and returns how much health it lost. */
    private static float hurtPlayer(DamageSource source, float amount) {
        standIn.setHealth(standIn.getMaxHealth());
        standIn.invulnerableTime = 0;
        float before = standIn.getHealth();
        standIn.hurt(source, amount);
        return before - standIn.getHealth();
    }

    /**
     * How hard mobs hit (balance.md sections 2 and 5): each boss's share is on a fist, a skull and a breath alike and on no attribute as well, the worlds'
     * shares reach ordinary mobs only, the two dials work at once, and one hit of a boss never takes more of a player than it may.
     */
    private static void checkMobBlows(ServerLevel level) {
        log("--- how hard mobs hit");
        final float small = 4.0f;
        Pig target = EntityType.PIG.create(level);
        target.moveTo(level.getSharedSpawnPos().getX() + 0.5, 250.0, level.getSharedSpawnPos().getZ() + 0.5);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        java.util.function.BiFunction<DamageSource, Float, Float> lost = (source, amount) -> {
            target.setHealth(1000.0f);
            target.invulnerableTime = 0;
            target.hurt(source, amount);
            return 1000.0f - target.getHealth();
        };
        var damage = level.damageSources();
        for (String name : List.of("minecraft:warden", "minecraft:wither", "minecraft:ender_dragon", "cataclysm:ender_golem", "cataclysm:ender_guardian",
                "cataclysm:ignis", "cataclysm:netherite_monstrosity")) {
            if (!(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(name)).create(level) instanceof net.minecraft.world.entity.Mob boss)) {
                log("SKIP " + name + " is not loaded");
                continue;
            }
            DifficultyScaling.Scale scale = DifficultyScaling.INSTANCE.scaleFor(boss.getType(), level.getDifficulty());
            float share = 1.0f + (float) scale.damageDealtPercent() / 100.0f;
            expectNear(name + ": a fist is worth " + share + " times", lost.apply(damage.mobAttack(boss), small), small * share);
            expectNear(name + ": a skull too", lost.apply(damage.witherSkull(new net.minecraft.world.entity.projectile.WitherSkull(EntityType.WITHER_SKULL, level), boss), small), small * share);
            expectNear(name + ": and its breath", lost.apply(damage.indirectMagic(new net.minecraft.world.entity.AreaEffectCloud(level, 0, 0, 0), boss), small), small * share);
            level.addFreshEntity(boss);
            var fist = boss.getAttribute(Attributes.ATTACK_DAMAGE);
            expect(name + ": nothing on its Attack Damage as well", scale.attackDamagePercent() == 0.0 && (fist == null || fist.getValue() == fist.getBaseValue()), true);
            boss.discard();
        }
        for (var place : List.of(Map.entry("minecraft:zombie", net.minecraft.world.level.Level.OVERWORLD), Map.entry("minecraft:wither_skeleton", net.minecraft.world.level.Level.NETHER),
                Map.entry("minecraft:piglin_brute", net.minecraft.world.level.Level.NETHER), Map.entry("minecraft:enderman", net.minecraft.world.level.Level.END),
                Map.entry("minecraft:pig", net.minecraft.world.level.Level.END), Map.entry("minecraft:wither", net.minecraft.world.level.Level.NETHER))) {
            var mob = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(place.getKey())).create(server.getLevel(place.getValue()));
            float expected = switch (place.getKey()) {
                case "minecraft:wither_skeleton", "minecraft:enderman" -> 1.0f + (float) DifficultyScaling.INSTANCE.worldDamagePercent(place.getValue(), level.getDifficulty()) / 100.0f;
                case "minecraft:wither" -> 1.0f + (float) DifficultyScaling.INSTANCE.scaleFor(mob.getType(), level.getDifficulty()).damageDealtPercent() / 100.0f;
                default -> 1.0f;
            };
            expectNear(place.getKey() + " in " + place.getValue().location() + " hits " + expected + " times as hard", lost.apply(damage.mobAttack(mob), small), small * expected);
        }
        expect("the Nether and the End do have a share", DifficultyScaling.INSTANCE.worldDamagePercent(net.minecraft.world.level.Level.END, level.getDifficulty())
                > DifficultyScaling.INSTANCE.worldDamagePercent(net.minecraft.world.level.Level.NETHER, level.getDifficulty())
                && DifficultyScaling.INSTANCE.worldDamagePercent(net.minecraft.world.level.Level.NETHER, level.getDifficulty()) > 0.0, true);

        var dials = com.ascension.combat.internal.mobs.MobConfig.INSTANCE;
        Zombie zombie = EntityType.ZOMBIE.create(level);
        var warden = EntityType.WARDEN.create(level);
        var wolf = EntityType.WOLF.create(level);
        wolf.setOwnerUUID(UUID.randomUUID());
        dials.mobDamage.set(0.5);
        dials.bossDamage.set(2.0);
        expectNear("mobDamage 0.5: a zombie hits half as hard at once", lost.apply(damage.mobAttack(zombie), small), small / 2);
        expectNear("bossDamage 2.0: the Warden twice as hard", lost.apply(damage.mobAttack(warden), small), small * 2);
        expectNear("a tamed wolf hits as before", lost.apply(damage.mobAttack(wolf), small), small);
        dials.mobDamage.set(1.0);
        dials.bossDamage.set(1.0);
        target.discard();
    }

    /** A hit far too big, from a boss that has a most and from one that has none, on a player with no armour at all. */
    private static void checkMostOfAHit(ServerLevel level) {
        var wither = EntityType.WITHER.create(level);
        double most = DifficultyScaling.INSTANCE.scaleFor(wither.getType(), level.getDifficulty()).mostHealthPercentAHit() / 100.0;
        standIn.setHealth(standIn.getMaxHealth());
        standIn.setAbsorptionAmount(0.0f);
        standIn.invulnerableTime = 0;
        standIn.hurt(level.damageSources().mobAttack(wither), 500.0f);
        expectNear("one hit of the Wither, however big, takes " + most + " of a player's health", 1.0f - standIn.getHealth() / standIn.getMaxHealth(), (float) most);
        // A small hit of the Wither, which adds a share of the player's own health to it, whoever the player is; magic, so Magic Resist cuts both parts.
        double share = DifficultyScaling.INSTANCE.scaleFor(wither.getType(), level.getDifficulty()).playerHealthPercentAHit() / 100.0;
        double kept = Math.pow(0.5, com.ascension.combat.api.stat.StatReader.value(standIn, com.ascension.combat.api.stat.CombatStats.MAGIC_RESIST) / 100.0);
        standIn.setHealth(standIn.getMaxHealth());
        standIn.invulnerableTime = 0;
        standIn.hurt(level.damageSources().indirectMagic(wither, wither), 1.0f);
        expect("the Wither has a share of your health in its hits", share > 0.0, true);
        expectNear("a small hit of the Wither takes itself and " + share + " of a player's health", standIn.getMaxHealth() - standIn.getHealth(),
                (float) ((1.0 * com.ascension.combat.internal.mobs.MobBlows.times(wither) + share * standIn.getMaxHealth()) * kept));
        standIn.setHealth(standIn.getMaxHealth());
        standIn.invulnerableTime = 0;
    }

    private static void helmet(net.minecraft.world.entity.Mob boss, boolean on) {
        try {
            boss.getClass().getMethod("setIsHelmetless", boolean.class).invoke(boss, !on);
        } catch (NoSuchMethodException none) {
            // only the Ender Guardian wears one
        } catch (ReflectiveOperationException error) {
            log("FAIL the helmet: " + error);
        }
    }

    /**
     * What we deal reaches a boss whole. Cataclysm's bosses took a fixed amount at once and a second until 2026-12-25; the pack's cataclysm-common.toml
     * switches that off, and these checks ask the bosses themselves, so they fail on a server that runs with Cataclysm's own numbers. The same file
     * switches off that far hits count less. What a boss still turns aside by its own rules (arrows in a half of its fight) is written down as NOTE and judged by nobody.
     */
    private static void checkNothingHeldBack(ServerLevel level) {
        log("--- what a boss lets through");
        final float[] arrived = new float[1];
        Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> ear = event -> arrived[0] += event.getAmount();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, ear);
        var came = standIn.position();
        ItemStack held = standIn.getMainHandItem();
        try {
            for (String name : List.of("cataclysm:ignis", "cataclysm:ender_guardian", "cataclysm:netherite_monstrosity", "cataclysm:ender_golem", "minecraft:warden", "minecraft:wither",
                    "minecraft:ender_dragon")) {
                if (!(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(name)).create(level) instanceof net.minecraft.world.entity.Mob boss)) {
                    log("SKIP " + name + " is not loaded");
                    continue;
                }
                boss.setNoAi(true);
                boss.moveTo(came.x, came.y, came.z + 4.0, 180.0f, 0.0f);
                level.addFreshEntity(boss);
                float whole = boss.getMaxHealth();
                standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                var head = boss instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon ? dragon.head : boss;
                java.util.function.BiFunction<DamageSource, Float, Float> blow = (source, amount) -> {
                    boss.setHealth(whole);
                    boss.invulnerableTime = 0;
                    arrived[0] = 0.0f;
                    head.hurt(source, amount);
                    return whole - boss.getHealth();
                };
                DamageSource fist = level.damageSources().playerAttack(standIn);
                boolean sleeper = name.endsWith("ender_golem");     // asleep it takes half of a hit, by its own rule
                if (name.startsWith("cataclysm:") && !sleeper) {
                    expect(name + ": Cataclysm's own limit is off, at once " + limit(boss, "DamageCap") + ", a second " + limit(boss, "DpsCap"),
                            limit(boss, "DamageCap") >= 999999.0f && limit(boss, "DpsCap") >= 999999.0f, true);
                }
                float lost = blow.apply(fist, 100.0f);
                expectNear(name + ": a blow of 100 arrives whole, before Armor (" + lost + " after it)", arrived[0], sleeper ? 50.0f : 100.0f);
                blow.apply(fist, whole / 5.0f);
                expectNear(name + ": and a blow of a fifth of its " + whole + " health", arrived[0], sleeper ? whole / 10.0f : whole / 5.0f);
                float sum = 0.0f;
                for (int i = 0; i < 20; i++) {
                    blow.apply(fist, 100.0f);
                    sum += arrived[0];
                }
                expectNear(name + ": and twenty of 100 in one tick", sum, sleeper ? 1000.0f : 2000.0f);

                float passes = (float) MagicDamage.passThrough(boss, standIn) * (sleeper ? 0.5f : 1.0f);
                boss.setHealth(whole);
                boss.invulnerableTime = 0;
                MagicDamage.applyStrike(boss, level.damageSources().indirectMagic(standIn, standIn), 0.08f * whole);
                expectNear(name + ": an ultimate's 8% is " + 0.08f * whole + ", " + 0.08f * whole * passes + " through " + (sleeper ? "its sleep and " : "") + "its Magic Resist", whole - boss.getHealth(), 0.08f * whole * passes);
                boss.setHealth(whole);
                MagicDamage.applyBeat(boss, level.damageSources().indirectMagic(standIn, standIn), 0.01f * whole);
                expectNear(name + ": a beat of 1% too", whole - boss.getHealth(), 0.01f * whole * passes);

                standIn.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CombatContent.VEIGOS_BLADE.get()));
                blow.apply(fist, 10.0f);
                float share = 0.04f + (float) (com.ascension.combat.internal.mechanics.AbilityScaling.VEIGO_CURRENT_HP_PER_AD
                        * com.ascension.combat.internal.mechanics.AbilityScaling.attackDamage(standIn));
                expectNear(name + ": a blow of 10 with Veigo's Blade carries " + share + " of the health it has", arrived[0], (sleeper ? 5.0f : 10.0f) + share * whole);
                standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

                StringBuilder far = new StringBuilder();
                for (int blocks : new int[] {4, 10, 14, 17, 20, 24, 28}) {
                    standIn.moveTo(came.x, came.y, came.z + 4.0 - blocks);
                    blow.apply(fist, 100.0f);
                    far.append(' ').append(blocks).append(" blocks: ").append(Math.round(arrived[0])).append(',');
                }
                log("NOTE " + name + ": of a hit of 100, by distance," + far);
                Arrow arrow = new Arrow(level, standIn, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
                if (name.startsWith("cataclysm:")) {
                    helmet(boss, false);     // the Guardian's own fight: no arrow does anything until its helmet is broken
                    for (int blocks : new int[] {24, 40, 60}) {
                        standIn.moveTo(came.x, came.y, came.z + 4.0 - blocks);
                        blow.apply(level.damageSources().arrow(arrow, standIn), 100.0f);
                        expectNear(name + ": an arrow of 100 shot from " + blocks + " blocks away arrives whole", arrived[0], sleeper ? 50.0f : 100.0f);
                    }
                    helmet(boss, true);
                }
                standIn.moveTo(came.x, came.y, came.z);
                blow.apply(level.damageSources().arrow(arrow, standIn), 100.0f);
                float full = arrived[0];
                boss.setHealth(whole * 0.45f);
                boss.invulnerableTime = 0;
                arrived[0] = 0.0f;
                head.hurt(level.damageSources().arrow(arrow, standIn), 100.0f);
                float hurt = arrived[0];
                boss.setHealth(whole * 0.45f);
                boss.invulnerableTime = 0;
                arrived[0] = 0.0f;
                head.hurt(fist, 100.0f);
                log("NOTE " + name + ": of an arrow of 100 arrive " + full + ", below half its health " + hurt + ", of a blow then " + arrived[0]);
                if (boss instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
                    dragon.setHealth(whole);
                    dragon.invulnerableTime = 0;
                    arrived[0] = 0.0f;
                    dragon.hurt(dragon.getSubEntities()[2], fist, 100.0f);
                    log("NOTE " + name + ": of a blow of 100 on its body arrive " + arrived[0]);
                }
                boss.setHealth(whole);
                boss.invulnerableTime = 0;
                arrived[0] = 0.0f;
                head.hurt(fist, 100.0f);
                lost = whole - boss.getHealth();
                head.hurt(fist, 100.0f);
                float second = whole - lost - boss.getHealth();
                head.hurt(fist, 150.0f);
                log("NOTE " + name + ": three blows in the same half second, of 100, 100 and 150, take " + lost + ", " + second + " and " + (whole - lost - second - boss.getHealth()));
                boss.discard();
            }
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ear);
            standIn.setItemInHand(InteractionHand.MAIN_HAND, held);
            standIn.moveTo(came.x, came.y, came.z);
        }
    }

    /**
     * A player's arrow counts whole on a boss whatever hit it a moment ago, and takes nothing from the hit after it ({@code ArrowsOnBosses}); on an ordinary
     * mob, on a player, and from a mob's bow the game's half second stands.
     */
    private static void checkArrowsOnBosses(ServerLevel level) {
        log("--- arrows on bosses");
        var came = standIn.position();
        ItemStack held = standIn.getMainHandItem();
        standIn.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var skeleton = EntityType.SKELETON.create(level);
        DamageSource sword = level.damageSources().playerAttack(standIn);
        java.util.function.IntFunction<DamageSource> shot = pierce -> {
            Arrow arrow = new Arrow(level, standIn, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
            if (pierce > 0) {
                CompoundTag data = new CompoundTag();
                arrow.addAdditionalSaveData(data);
                data.putByte("PierceLevel", (byte) pierce);
                arrow.readAdditionalSaveData(data);
            }
            return level.damageSources().arrow(arrow, standIn);
        };
        try {
            for (String name : List.of("cataclysm:ignis", "cataclysm:netherite_monstrosity", "minecraft:warden", "minecraft:wither", "minecraft:ender_dragon", "minecraft:zombie")) {
                if (!(BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(name)).create(level) instanceof net.minecraft.world.entity.Mob mob)) {
                    log("SKIP " + name + " is not loaded");
                    continue;
                }
                mob.setNoAi(true);
                mob.moveTo(came.x, came.y, came.z + 4.0, 180.0f, 0.0f);
                boolean boss = !name.endsWith("zombie");
                if (!boss) {
                    mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
                }
                level.addFreshEntity(mob);
                Entity aim = mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon ? dragon.head : mob;
                java.util.function.BiFunction<DamageSource, Float, Float> blow = (source, amount) -> {
                    float before = mob.getHealth();
                    aim.hurt(source, amount);
                    return before - mob.getHealth();
                };
                Runnable fresh = () -> {
                    mob.setHealth(mob.getMaxHealth());
                    mob.invulnerableTime = 0;
                    mob.lastHurt = 0.0f;
                };
                fresh.run();
                float twenty = blow.apply(level.damageSources().generic(), 20.0f);
                fresh.run();
                float whole = blow.apply(shot.apply(0), 60.0f);
                fresh.run();
                float cut = blow.apply(sword, 100.0f);
                mob.invulnerableTime--;
                float after = blow.apply(shot.apply(0), 60.0f);
                expectNear(name + ": an arrow of 60 one tick after a sword's blow", after, boss ? whole : 0.0f);
                expect(name + ": and the half second after the blow is as it was", mob.invulnerableTime == 19 && mob.lastHurt == 100.0f, true);
                expectNear(name + ": so any other hit, of 120, counts for 20 in it", blow.apply(level.damageSources().generic(), 120.0f), twenty);
                fresh.run();
                blow.apply(shot.apply(0), 100.0f);
                mob.invulnerableTime = Math.max(0, mob.invulnerableTime - 1);
                expectNear(name + ": a sword's blow of 100 one tick after an arrow of 100", blow.apply(sword, 100.0f), boss ? cut : 0.0f);
                fresh.run();
                float three = blow.apply(shot.apply(0), 60.0f) + blow.apply(shot.apply(0), 60.0f) + blow.apply(shot.apply(0), 60.0f);
                expectNear(name + ": three arrows of one shot", three, boss ? 3.0f * whole : whole);
                fresh.run();
                DamageSource through = shot.apply(4);
                float first = blow.apply(through, 40.0f);
                expectNear(name + ": one piercing arrow that finds it twice, for 40 and for 60, is worth 60", first + blow.apply(through, 60.0f), whole);
                fresh.run();
                blow.apply(sword, 100.0f);
                expectNear(name + ": a skeleton's arrow after a blow is held back as ever",
                        blow.apply(level.damageSources().arrow(new Arrow(level, skeleton, new ItemStack(net.minecraft.world.item.Items.ARROW), null), skeleton), 60.0f), 0.0f);
                fresh.run();
                blow.apply(sword, 100.0f);
                var trident = new net.minecraft.world.entity.projectile.ThrownTrident(level, standIn, new ItemStack(net.minecraft.world.item.Items.TRIDENT));
                expectNear(name + ": a thrown trident", blow.apply(level.damageSources().trident(trident, standIn), 60.0f), boss ? whole : 0.0f);
                if (mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss) {
                    mob.setHealth(mob.getMaxHealth() * 0.45f);
                    expectNear(name + ": below half its health still no arrow", blow.apply(shot.apply(0), 60.0f), 0.0f);
                }
                mob.discard();
            }
        } finally {
            standIn.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
    }

    /** What a Cataclysm boss itself says about its limit: we do not compile against Cataclysm. */
    private static float limit(LivingEntity boss, String which) {
        try {
            return (float) boss.getClass().getMethod(which).invoke(boss);
        } catch (ReflectiveOperationException e) {
            fail("no " + which + " on " + boss.getType() + ": " + e);
            return 0.0f;
        }
    }

    /**
     * The seven bosses (six, and the Ender Dragon) reach the health the balance gives them. Vanilla clamps Max Health at 1,024 (ADR-0027), so before the
     * ceiling was raised every one of these came out at exactly 1,024. Each is added to the world and read in the same tick
     * (so it never gets to act), then removed.
     */
    private static void checkBossHealth(ServerLevel level) {
        log("--- boss health (vanilla's own ceiling is 1024)");
        expect("Max Health's ceiling is above vanilla's 1024",
                ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue() > 1024.0, true);
        for (String name : List.of("minecraft:warden", "minecraft:wither", "minecraft:ender_dragon", "cataclysm:ender_golem", "cataclysm:ender_guardian",
                "cataclysm:ignis", "cataclysm:netherite_monstrosity")) {
            ResourceLocation id = ResourceLocation.parse(name);
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                log("SKIP " + name + " is not loaded");
                continue;
            }
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            DifficultyScaling.Scale scale = DifficultyScaling.INSTANCE.scaleFor(type, level.getDifficulty());
            Entity boss = type.create(level);
            if (!scale.hasHealthTotal() || !(boss instanceof LivingEntity living)) {
                fail(name + " has no health total in the data for " + level.getDifficulty());
                continue;
            }
            living.moveTo(level.getSharedSpawnPos().getX() + 0.5, level.getSharedSpawnPos().getY() + 1.0,
                    level.getSharedSpawnPos().getZ() + 0.5);
            level.addFreshEntity(living);
            if (Math.abs(living.getMaxHealth() - scale.healthTotal()) > 0.5) {
                var instance = living.getAttribute(Attributes.MAX_HEALTH);
                log("   " + name + " base " + instance.getBaseValue() + ", modifiers:");
                for (AttributeModifier modifier : instance.getModifiers()) {
                    log("     " + modifier.id() + " " + modifier.operation() + " " + modifier.amount());
                }
            }
            expectNear(name + " has " + (int) scale.healthTotal() + " health on " + level.getDifficulty().getKey()
                    + ", and starts full", living.getMaxHealth(), (float) scale.healthTotal());
            expectNear(name + " starts at full health", living.getHealth(), (float) scale.healthTotal());
            var attackDamage = living.getAttribute(Attributes.ATTACK_DAMAGE);
            log("   " + name + " on " + level.getDifficulty().getKey() + ": health " + living.getMaxHealth() + ", Armor "
                    + living.getAttributeValue(CombatAttributes.ARMOR) + ", Magic Resist " + living.getAttributeValue(CombatAttributes.MAGIC_RESIST)
                    + ", Attack Damage " + (attackDamage == null ? "none (fixed hits)" : String.valueOf(attackDamage.getValue())));
            living.discard();
        }
    }

    /**
     * A mob keeps its health when its chunk unloads and loads again, or the server restarts. The game reads a mob's saved health before we
     * give it its share for the difficulty, and cuts it down to the maximum it has at that moment: a share that is not saved with the mob
     * let a boss at half of 3,000 come back with its bare 300.
     */
    private static void checkHealthAcrossUnload(ServerLevel level) {
        log("--- health of a mob whose chunk unloads and loads again");
        for (String name : List.of("minecraft:zombie", "minecraft:warden", "minecraft:wither", "minecraft:ender_dragon", "cataclysm:ender_golem",
                "cataclysm:ender_guardian", "cataclysm:ignis", "cataclysm:netherite_monstrosity")) {
            ResourceLocation id = ResourceLocation.parse(name);
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id) || !(BuiltInRegistries.ENTITY_TYPE.get(id).create(level) instanceof LivingEntity fresh)) {
                log("SKIP " + name + " is not loaded");
                continue;
            }
            fresh.moveTo(level.getSharedSpawnPos().getX() + 0.5, level.getSharedSpawnPos().getY() + 1.0, level.getSharedSpawnPos().getZ() + 0.5);
            level.addFreshEntity(fresh);
            float full = fresh.getMaxHealth();
            LivingEntity mob = unloadAndLoad(level, fresh, saved -> { });
            expectNear(name + " comes back full", mob.getHealth(), full);
            mob.setHealth(full * 0.9f);
            mob = unloadAndLoad(level, unloadAndLoad(level, mob, saved -> { }), saved -> { });
            expectNear(name + " hurt a little comes back as it was, twice", mob.getHealth(), full * 0.9f);
            expectNear(name + " still has the same most", mob.getMaxHealth(), full);

            // Taken out and put in as somebody carried to another world is: not new, so not healed.
            CompoundTag carried = new CompoundTag();
            mob.save(carried);
            mob.discard();
            mob = (LivingEntity) EntityType.loadEntityRecursive(carried, level, entity -> entity);
            level.addDuringTeleport(mob);
            expectNear(name + " carried to another world hurt stays hurt", mob.getHealth(), full * 0.9f);

            // As a world from before this was mended holds it: no share saved, and the health cut to the bare maximum.
            float[] bare = new float[1];
            Consumer<CompoundTag> old = saved -> {
                for (Tag attribute : saved.getList("attributes", Tag.TAG_COMPOUND)) {
                    ((CompoundTag) attribute).getList("modifiers", Tag.TAG_COMPOUND)
                            .removeIf(modifier -> ((CompoundTag) modifier).getString("id").startsWith(AscensionCombat.MOD_ID + ":mob_stats/"));
                }
                saved.putFloat("Health", bare[0]);
            };
            bare[0] = full;
            mob = unloadAndLoad(level, mob, old);
            expectNear(name + " from an older world, cut to its bare maximum, is whole again", mob.getHealth(), full);
            LivingEntity built = (LivingEntity) BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            built.moveTo(mob.position());
            level.addWorldGenChunkEntities(Stream.of(built));
            expectNear(name + " its structure was built with starts full", built.getHealth(), full);
            built.discard();
            bare[0] = 5.0f;
            mob = unloadAndLoad(level, mob, old);
            expectNear(name + " from an older world, badly hurt, stays hurt", mob.getHealth(), 5.0f);
            mob.discard();
        }
    }

    /** The mob as its chunk brings it back: written down, taken out of the world, read and put in again the way a chunk does it. */
    private static LivingEntity unloadAndLoad(ServerLevel level, LivingEntity mob, Consumer<CompoundTag> change) {
        CompoundTag saved = new CompoundTag();
        mob.save(saved);
        mob.discard();
        change.accept(saved);
        Entity back = EntityType.loadEntityRecursive(saved, level, entity -> entity);
        level.addLegacyChunkEntities(Stream.of(back));
        return (LivingEntity) back;
    }

    // ------------------------------------------------------------------------------------------

    private static void setStat(LivingEntity entity, DeferredHolder<Attribute, Attribute> stat, double value) {
        entity.getAttribute(stat).setBaseValue(value);
    }

    /** Hurts the pig with one hit from full health and checks how much of it landed. */
    private static void hit(String what, Pig pig, DamageSource source, float expected) {
        pig.setHealth(pig.getMaxHealth());
        pig.invulnerableTime = 0;
        float before = pig.getHealth();
        pig.hurt(source, HIT);
        expectNear(what + ": " + expected + " of " + HIT, before - pig.getHealth(), expected);
    }

    private static void expectNear(String what, float actual, float expected) {
        checks++;
        if (Math.abs(actual - expected) <= TOLERANCE * Math.max(1.0f, expected)) {
            log("PASS " + what + " (got " + String.format("%.2f", actual) + ")");
        } else {
            failures++;
            log("FAIL " + what + " (got " + String.format("%.2f", actual) + ")");
        }
    }

    private static void expect(String what, boolean actual, boolean expected) {
        checks++;
        if (actual == expected) {
            log("PASS " + what);
        } else {
            failures++;
            log("FAIL " + what + " (got " + actual + ")");
        }
    }

    private static void expectCount(String what, int actual, int expected) {
        checks++;
        if (actual == expected) {
            log("PASS " + what);
        } else {
            failures++;
            log("FAIL " + what + " (got " + actual + ")");
        }
    }

    private static void fail(String message) {
        checks++;
        failures++;
        log("FAIL " + message);
    }

    private static void log(String message) {
        System.out.println("[damage-checks] " + message);
    }

    /**
     * Keen Edge goes with Sharpness (Sanchit, 2026-10-22), Warding still does not go with Protection, and the anvil refuses a seventh
     * enchantment on an ordinary item (a eighth on a legendary one) but still lets an existing one rise a level.
     */
    private static void checkEnchantmentLimits(ServerLevel level,
            net.minecraft.core.HolderGetter<net.minecraft.world.item.enchantment.Enchantment> enchantments) {
        log("--- enchantment compatibility and the limit");
        var ench = (java.util.function.Function<String, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>) path ->
                enchantments.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,
                        ResourceLocation.parse(path)));
        expectCount("Keen Edge goes with Sharpness", net.minecraft.world.item.enchantment.Enchantment.areCompatible(
                ench.apply("ascension_combat:keen_edge"), ench.apply("minecraft:sharpness")) ? 1 : 0, 1);
        expectCount("Warding does not go with Protection", net.minecraft.world.item.enchantment.Enchantment.areCompatible(
                ench.apply("ascension_combat:warding"), ench.apply("minecraft:protection")) ? 1 : 0, 0);

        String[] six = {"minecraft:sharpness", "ascension_combat:keen_edge", "ascension_combat:leech", "ascension_combat:arcane_edge",
                "ascension_combat:spellpiercing", "minecraft:unbreaking"};
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        for (String path : six) {
            sword.enchant(ench.apply(path), 1);
        }
        expectCount("a sword takes six enchantments, Keen Edge and Sharpness together", sword.getEnchantments().size(), 6);
        ItemStack mending = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        mending.enchant(ench.apply("minecraft:mending"), 1);
        ItemStack upgrade = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        upgrade.enchant(ench.apply("minecraft:sharpness"), 2);
        expectCount("the anvil refuses a seventh on an ordinary sword", anvilCancelled(sword, mending) ? 1 : 0, 1);
        expectCount("but lets an enchantment it has rise a level", anvilCancelled(sword, upgrade) ? 1 : 0, 0);

        ItemStack legendary = new ItemStack(CombatContent.VEIGOS_BLADE.get());
        for (String path : six) {
            legendary.enchant(ench.apply(path), 1);
        }
        expectCount("a legendary item takes a seventh", anvilCancelled(legendary, mending) ? 1 : 0, 0);
        legendary.enchant(ench.apply("minecraft:mending"), 1);
        ItemStack looting = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        looting.enchant(ench.apply("minecraft:looting"), 1);
        expectCount("and refuses an eighth", anvilCancelled(legendary, looting) ? 1 : 0, 1);
    }

    private static boolean anvilCancelled(ItemStack left, ItemStack right) {
        net.neoforged.neoforge.event.AnvilUpdateEvent anvil = new net.neoforged.neoforge.event.AnvilUpdateEvent(left, right, "", 0, standIn);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(anvil);
        return anvil.isCanceled();
    }

    /** The Enchantment Library: books go in and join, a combination that fits comes out on a blank book for experience levels. */
    private static void checkEnchantmentLibrary(ServerLevel level,
            net.minecraft.core.HolderGetter<net.minecraft.world.item.enchantment.Enchantment> enchantments) {
        log("--- the Enchantment Library");
        var ench = (java.util.function.Function<String, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>) path ->
                enchantments.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT,
                        ResourceLocation.parse(path)));
        var library = new com.ascension.combat.internal.enchanting.library.EnchantmentLibraryBlockEntity(
                standIn.blockPosition(), com.ascension.combat.internal.enchanting.library.LibraryContent.BLOCK.get().defaultBlockState());
        var menu = new com.ascension.combat.internal.enchanting.library.LibraryMenu(
                1, standIn.getInventory(), library, net.minecraft.world.inventory.ContainerLevelAccess.NULL);
        ItemStack sharp = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        sharp.enchant(ench.apply("minecraft:sharpness"), 3);
        menu.getSlot(com.ascension.combat.internal.enchanting.library.LibraryMenu.INPUT).set(sharp.copy());
        expectCount("a Sharpness III book put in is stored at III", library.store().level("minecraft:sharpness"), 3);
        expectCount("and the input slot is empty again", menu.getSlot(0).getItem().isEmpty() ? 1 : 0, 1);
        menu.getSlot(0).set(sharp.copy());
        expectCount("a second Sharpness III joins into IV", library.store().level("minecraft:sharpness"), 4);
        ItemStack keen = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        keen.enchant(ench.apply("ascension_combat:keen_edge"), 2);
        menu.getSlot(0).set(keen);
        ItemStack prot = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        prot.enchant(ench.apply("minecraft:protection"), 4);
        menu.getSlot(0).set(prot);
        ItemStack warding = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        warding.enchant(ench.apply("ascension_combat:warding"), 2);
        menu.getSlot(0).set(warding);
        menu.broadcastChanges();

        var catalog = menu.catalog();
        int sharpness = -1;
        int keenEdge = -1;
        int protection = -1;
        int wardingIndex = -1;
        for (int i = 0; i < catalog.size(); i++) {
            String id = catalog.get(i).getKey().location().toString();
            switch (id) {
                case "minecraft:sharpness" -> sharpness = i;
                case "ascension_combat:keen_edge" -> keenEdge = i;
                case "minecraft:protection" -> protection = i;
                case "ascension_combat:warding" -> wardingIndex = i;
                default -> { }
            }
        }
        expectCount("Sharpness is picked", menu.clickMenuButton(standIn, sharpness) ? 1 : 0, 1);
        expectCount("Keen Edge is picked beside it", menu.clickMenuButton(standIn, keenEdge) ? 1 : 0, 1);
        expectCount("Protection is picked too", menu.clickMenuButton(standIn, protection) ? 1 : 0, 1);
        expectCount("Warding is refused beside Protection", menu.clickMenuButton(standIn, wardingIndex) ? 1 : 0, 0);
        expectCount("taking without a blank book gives nothing", menu.clickMenuButton(standIn, catalog.size()) ? 1 : 0, 0);

        menu.getSlot(com.ascension.combat.internal.enchanting.library.LibraryMenu.BLANK)
                .set(new ItemStack(net.minecraft.world.item.Items.BOOK));
        standIn.experienceLevel = 0;
        expectCount("without the levels it is refused", menu.clickMenuButton(standIn, catalog.size()) ? 1 : 0, 0);
        standIn.experienceLevel = 30;
        expectCount("with the levels it is taken", menu.clickMenuButton(standIn, catalog.size()) ? 1 : 0, 1);
        ItemStack made = menu.getSlot(com.ascension.combat.internal.enchanting.library.LibraryMenu.OUTPUT).getItem();
        var stored = made.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        expectCount("the book holds three enchantments", stored.size(), 3);
        expectCount("Sharpness on it is IV", stored.getLevel(ench.apply("minecraft:sharpness")), 4);
        expectCount("the blank book was used up", menu.getSlot(1).getItem().isEmpty() ? 1 : 0, 1);
        expectCount("it cost 4 + 2 + 4 = 10 levels", standIn.experienceLevel, 20);
        expectCount("and the library still holds Sharpness IV", library.store().level("minecraft:sharpness"), 4);
        standIn.experienceLevel = 0;
    }
}
