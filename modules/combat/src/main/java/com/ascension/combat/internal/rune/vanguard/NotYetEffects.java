package com.ascension.combat.internal.rune.vanguard;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.internal.mechanics.DurationState;
import com.ascension.combat.internal.mechanics.NoHit;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RuneHits;
import com.ascension.combat.internal.rune.Runes;

import java.util.Optional;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Vanguard's Not Yet keystone (docs/technical/rune-system.md section 4.1): a share of every blow you take waits and is paid over the next seconds, and
 * every full hit you land strikes off some of what you still owe. Back off and you pay all of it; stay in and a good part never comes.
 *
 * <p>The debt is damage over time of the kind {@code ascension_combat:not_yet}, which says how long it takes. It is what was left of the blow after
 * your defence, so nothing cuts it a second time. Other numbers are the rune's: {@code waits} and {@code struck_off}, both fractions.
 */
public final class NotYetEffects {

    public static final ResourceLocation ID = Runes.id("not_yet");
    public static final ResourceKey<LingeringKind> OWED = ResourceKey.create(LingeringKind.REGISTRY, ID);

    private NotYetEffects() {
    }

    public static void register(IEventBus bus) {
        // After whatever adds to the blow, before the last ones look whether it kills.
        bus.addListener(EventPriority.LOW, NotYetEffects::onBlow);
        bus.addListener(NotYetEffects::onHit);
    }

    private static void onBlow(LivingDamageEvent.Pre event) {
        float blow = event.getNewDamage();
        if (blow <= 0.0f || LingeringDamage.isBeat() || !(event.getEntity() instanceof ServerPlayer player)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Optional<RuneDefinition> rune = Runes.active(player, ID);
        if (rune.isEmpty()) {
            return;
        }
        float waits = blow * (float) rune.get().value("waits", 0.33);
        LivingEntity by = event.getSource().getEntity() instanceof LivingEntity living ? living : null;
        if (LingeringDamage.setAmount(player, by, OWED, waits)) {
            event.setNewDamage(blow - waits);
        }
    }

    private static void onHit(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer player) || NoHit.now()) {
            return;
        }
        Optional<RuneDefinition> rune = Runes.active(player, ID);
        long now = player.level().getGameTime();
        if (rune.isEmpty() || !RuneHits.charged(event.getSource(), player, event.getEntity(), now)) {
            return;
        }
        // One swing through five enemies is one full hit.
        DurationState struck = player.getData(RuneAttachments.NOT_YET_STRUCK);
        if (!struck.isActive(now)) {
            struck.activateUntil(now + 1);
            LingeringDamage.ease(player, OWED, (float) rune.get().value("struck_off", 0.15));
        }
    }
}
