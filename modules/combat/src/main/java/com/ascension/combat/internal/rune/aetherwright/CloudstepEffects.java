package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.rune.DoubleJumpGuards;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.lingering.Lingering;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.Runes;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aetherwright's Cloudstep minor (docs/technical/rune-system.md section 4.3; Sanchit, 2026-12-15, after Terraria's Cloud in a
 * Bottle): a second jump in mid-air, once each time you are in the air, and a short burst after you land from it.
 *
 * <p><strong>The jump is the client's, the bonus is the server's.</strong> A player's movement is client-authoritative, so the
 * client ({@code CloudstepInput}) gives itself the jump the moment the key is pressed, with no wait for the server, and tells
 * the server in a one-byte packet. The server only keeps score: it checks the rune and that the extra jump is unspent, marks
 * it spent ({@link CloudstepState}), and puffs a cloud so everyone sees it. The jump has no cooldown; spending it again needs a
 * landing. Pressing jump while a gliding gear would take the press (an Elytra, wings, a paraglider) does nothing
 * ({@link DoubleJumpGuards}).
 *
 * <p><strong>The bonus.</strong> Landing on the ground from a spent jump gives {@code speed_bonus} move speed that fades to
 * nothing over {@code bonus_seconds}, and {@code damage_bonus} more of all the damage you deal for the same time, then rests for
 * {@code cooldown_seconds} from the landing, so jumping over and over earns it once. The speed is a stat modifier that is
 * rewritten in steps of two points, so it is sent a handful of times and not every tick; the per-tick check does nothing at all
 * for a player who is not mid-airtime or mid-bonus.
 */
public final class CloudstepEffects {

    public static final ResourceLocation ID = Runes.id("cloudstep");

    private static final ResourceLocation SPEED_ID = Runes.id("rune/cloudstep_move_speed");
    private static final ResourceLocation JUMP_ID = Runes.id("rune/cloudstep_jump_strength");
    private static final ResourceLocation FALL_ID = Runes.id("rune/cloudstep_safe_fall");

    /** The speed modifier moves in steps of this many percentage points. */
    private static final double SPEED_STEP = 2.0;

    private CloudstepEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(CloudstepEffects::onPlayerTick);
        bus.addListener(CloudstepEffects::onIncomingDamage);
    }

    /**
     * Puts the rune's jump on the player, or takes it off: the ground jump is made stronger so it clears {@code jump_blocks}
     * (the game's own jump-strength attribute, which the client reads too, so nothing is guessed on either side), and a fall
     * hurts {@code safe_fall_bonus} blocks later, so the heights the rune's own jumps reach do not cost health. Called when the
     * page is saved, at login and on respawn, never per tick.
     */
    public static void refresh(ServerPlayer player) {
        Optional<RuneDefinition> rune = Runes.active(player, ID);
        double push = rune.map(values -> JumpPhysics.pushToClear(values.value("jump_blocks", 2.0)) - JumpPhysics.VANILLA_PUSH).orElse(0.0);
        double fall = rune.map(values -> values.value("safe_fall_bonus", 3.0)).orElse(0.0);
        RuneModifiers.set(player, Attributes.JUMP_STRENGTH, JUMP_ID, push, AttributeModifier.Operation.ADD_VALUE);
        RuneModifiers.set(player, Attributes.SAFE_FALL_DISTANCE, FALL_ID, fall, AttributeModifier.Operation.ADD_VALUE);
    }

    /** The client double-jumped. Spends the airtime's extra jump if the rune is on the page and nothing forbids it. */
    public static void jump(ServerPlayer player) {
        if (Runes.active(player, ID).isEmpty() || player.onGround() || grounded(player) || player.isSpectator()
                || DoubleJumpGuards.blocked(player) || com.ascension.combat.internal.mechanics.Stasis.holds(player)) {
            return;
        }
        if (!player.getData(RuneAttachments.CLOUDSTEP.get()).spend()) {
            return;
        }
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 10, 0.25, 0.05, 0.25, 0.02);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.5f, 1.5f);
        }
    }

    /** Water, lava, a ladder or a vehicle: the airtime is over, and no jump here is a second one. */
    private static boolean grounded(ServerPlayer player) {
        return player.isInWater() || player.isInLava() || player.onClimbable() || player.isPassenger();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CloudstepState state = player.getData(RuneAttachments.CLOUDSTEP.get());
        long now = player.level().getGameTime();
        if (!state.busy(now)) {
            return;
        }

        Optional<RuneDefinition> rune = Runes.active(player, ID);
        if (rune.isEmpty()) {
            // Swapped out mid-flight or mid-bonus: nothing is left running.
            state.clear();
            setSpeed(player, state, 0.0);
            return;
        }

        RuneDefinition values = rune.get();
        if (state.jumped() && (player.onGround() || grounded(player))) {
            state.land(now, values.ticks("bonus_seconds", 2.0), values.ticks("cooldown_seconds", 10.0), player.onGround());
        }
        if (state.active(now)) {
            double speed = CloudstepState.speedAt(values.value("speed_bonus", 0.20) * 100.0, state.remaining(now), SPEED_STEP);
            if (speed != state.appliedSpeed()) {
                setSpeed(player, state, speed);
            }
        } else if (state.appliedSpeed() != 0.0) {
            setSpeed(player, state, 0.0);
        }
    }

    private static void setSpeed(ServerPlayer player, CloudstepState state, double percent) {
        RuneModifiers.setStat(player, CombatStats.MOVE_SPEED, SPEED_ID, percent);
        state.applied(percent);
    }

    /** All the damage the player deals, from a sword to a star, is a little more while the bonus runs. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (Lingering.isBeat()) {
            return;
        }
        if (event.getAmount() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || attacker == event.getEntity()) {
            return;
        }
        if (!attacker.getData(RuneAttachments.CLOUDSTEP.get()).active(attacker.level().getGameTime())) {
            return;
        }
        Optional<RuneDefinition> rune = Runes.active(attacker, ID);
        if (rune.isPresent()) {
            event.setAmount(event.getAmount() * (1.0f + (float) rune.get().value("damage_bonus", 0.10)));
        }
    }
}
