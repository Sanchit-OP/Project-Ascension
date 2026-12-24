package com.ascension.combat.internal.mobs;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.lingering.LingeringDamage;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * How hard a mob's hits land (docs/progression/balance.md sections 2 and 5), whatever it hits with: a fist, a skull, breath, a blast. An Attack Damage
 * attribute raises fists alone, and the Wither and the Ender Dragon have none, so their numbers did nothing until this.
 *
 * <p>The share comes from {@link DifficultyScaling}: a boss's own ({@code damage_dealt_percent}), and for the other hostile mobs the world they fight in. It is
 * put on the hit before Armor and Magic Resist. A mob written there with a share on its hits has none on its attribute, so nothing counts twice. What has
 * no attacker any more when it hurts (the Wither's decay, fire, lava) is not touched, and neither are tamed animals.
 *
 * <p>A boss that is met with 70 health and with 200 may add a share of the struck player's own maximum health to each hit ({@code
 * player_health_percent_a_hit}), which Armor and Magic Resist cut like the rest. And because Cataclysm's bosses do the same by themselves, a boss may have a
 * most: after Armor, one hit never takes more than {@code most_health_percent_a_hit} of a player's maximum health.
 */
public final class MobBlows {

    private static final TagKey<EntityType<?>> BOSS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "tier/boss"));

    private MobBlows() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, MobBlows::onHit);
        bus.addListener(EventPriority.HIGHEST, MobBlows::onDamage);
    }

    private static void onHit(LivingIncomingDamageEvent event) {
        // A beat of damage over time was worth its full number when it was set: what Not Yet still owes comes in the boss's name and must not grow twice.
        if (event.getSource().getEntity() instanceof Mob mob && mob != event.getEntity() && !LingeringDamage.isBeat()) {
            float amount = event.getAmount() * (float) times(mob);
            if (event.getEntity() instanceof Player player && amount > 0.0f) {
                amount += (float) (scaleOf(mob).playerHealthPercentAHit() / 100.0 * dial(mob, scaleOf(mob)) * player.getMaxHealth());
            }
            if (amount != event.getAmount()) {
                event.setAmount(amount);
            }
        }
    }

    /** What a hit of {@code mob} is multiplied by, where it stands now. */
    public static double times(Mob mob) {
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) {
            return 1.0;
        }
        DifficultyScaling.Scale scale = scaleOf(mob);
        double times = 1.0 + scale.damageDealtPercent() / 100.0;
        if (!isBoss(mob, scale) && mob instanceof Enemy && !scale.sameInEveryWorld()) {
            times *= 1.0 + DifficultyScaling.INSTANCE.worldDamagePercent(mob.level().dimension(), mob.level().getDifficulty()) / 100.0;
        }
        return times * dial(mob, scale);
    }

    private static boolean isBoss(Mob mob, DifficultyScaling.Scale scale) {
        return scale.hasHealthTotal() || mob.getType().is(BOSS);
    }

    private static double dial(Mob mob, DifficultyScaling.Scale scale) {
        return (isBoss(mob, scale) ? MobConfig.INSTANCE.bossDamage : MobConfig.INSTANCE.mobDamage).get();
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof Player player && event.getSource().getEntity() instanceof Mob mob) {
            double most = scaleOf(mob).mostHealthPercentAHit() / 100.0 * player.getMaxHealth();
            if (event.getNewDamage() > most) {      // never true without one (NaN)
                event.setNewDamage((float) most);
            }
        }
    }

    private static DifficultyScaling.Scale scaleOf(Mob mob) {
        return DifficultyScaling.INSTANCE.scaleFor(mob.getType(), mob.level().getDifficulty());
    }
}
