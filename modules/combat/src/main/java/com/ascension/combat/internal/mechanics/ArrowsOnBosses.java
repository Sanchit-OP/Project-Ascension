package com.ascension.combat.internal.mechanics;

import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.ultimate.Ultimates;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A player's arrow always does its whole damage to a boss (Sanchit 2026-12-25). For half a second after any hit the game lets a second one count only for
 * what it has more than the first. Better Combat lifts that for blows with a weapon in the hand, so beside a friend with a fast sword an archer did almost
 * nothing. Here the half second is put to nothing for the arrow and given back as it was, as {@link MagicDamage#applyStrike} does for a rune's strike: the
 * arrow neither loses to the hit before it nor takes anything from the hit after it.
 *
 * <p>For bows, crossbows and a thrown trident, and for bosses only ({@link Ultimates#BOSSES}). Ordinary mobs, players, and the arrows of mobs keep the
 * game's rule, and what a boss turns aside by its own rules never comes this far.
 */
public final class ArrowsOnBosses {

    /** The boss an arrow is hurting now, by network id, and what the hit before had taken: for the length of one blow, on the server's thread only. */
    private static int struck = -1;
    private static float tookBefore;

    private ArrowsOnBosses() {
    }

    /** Last, when the weapons and runes have said what the arrow is worth. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide() || !ofAPlayer(event.getSource()) || !boss.getType().is(Ultimates.BOSSES)) {
            return;
        }
        AbstractArrow arrow = (AbstractArrow) event.getSource().getDirectEntity();
        if (arrow.getPierceLevel() > 0 && !once(event, arrow, boss)) {
            return;
        }
        struck = boss.getId();
        tookBefore = boss.lastHurt;
        event.setInvulnerabilityTicks(boss.invulnerableTime);
        boss.invulnerableTime = 0;
    }

    /**
     * To a piercing arrow the Ender Dragon is eight creatures. The half second used to see to it that one arrow through a wing and the head was worth the
     * better of the two; now this does.
     */
    private static boolean once(LivingIncomingDamageEvent event, AbstractArrow arrow, LivingEntity boss) {
        Int2FloatOpenHashMap dealt = arrow.getData(CombatAttachments.ARROW_DEALT_TO_BOSS);
        float before = dealt.get(boss.getId());
        if (event.getAmount() <= before) {
            event.setCanceled(true);
            return false;
        }
        dealt.put(boss.getId(), event.getAmount());
        event.setAmount(event.getAmount() - before);
        return true;
    }

    /** Last, when everything the arrow set off has been dealt. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity().getId() == struck && ofAPlayer(event.getSource())) {
            event.getEntity().lastHurt = tookBefore;
            struck = -1;
        }
    }

    private static boolean ofAPlayer(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow && source.getEntity() instanceof Player;
    }
}
