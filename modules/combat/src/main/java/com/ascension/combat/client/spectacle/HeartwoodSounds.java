package com.ascension.combat.client.spectacle;

import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.weapons.HeartwoodOfPallasEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * What Heartwood of Pallas sounds like, as its player uses it. One draw is one sound, as long as the pull towards a Hunt; a bow kept drawn creaks on until it
 * is let go; and both end the moment the hand does. Every shot leaves with this bow's own string, and a Hunt is heard on its way for as long as it flies.
 */
final class HeartwoodSounds {

    /** The held bow begins as the last of the draw dies away. */
    private static final int HOLD_FROM = HeartwoodOfPallasEffects.CHARGE_THRESHOLD_TICKS - 2;
    /** A draw that cannot become a Hunt, and the ordinary arrow it looses. */
    private static final float ORDINARY = 0.6f;
    /** How far the server's shot and the shooter seen here may lie apart: a glider covers this in the time a packet takes. */
    private static final double REACH = 8.0;

    private HeartwoodSounds() {
    }

    static void tick(ClientLevel level, Player self) {
        for (Player holder : level.players()) {
            int ticks = drawn(holder);
            if (ticks == 1 || ticks == HOLD_FROM) {
                float loud = HeartwoodDraw.huntTicks(self) >= 0 && holder == self ? 1.0f : ORDINARY * heard(holder == self);
                Minecraft.getInstance().getSoundManager().play(new Bent(holder, ticks, loud));
            }
        }
    }

    /** The shot on its way, from the arrow of this id once it is there. */
    static void fly(int arrowId, Vec3 from, boolean mine) {
        Minecraft.getInstance().getSoundManager().play(new Flying(arrowId, from, heard(mine)));
    }

    /**
     * The game plays its own bow's shot for every bow. A Hunt has already been heard by then, so for it that sound is dropped; Heartwood's ordinary arrows
     * have the same string, played softer.
     */
    static void inPlaceOfTheGames(PlaySoundEvent event) {
        SoundInstance shot = event.getSound();
        ClientLevel level = Minecraft.getInstance().level;
        if (shot == null || level == null || shot.getSource() != SoundSource.PLAYERS || !shot.getLocation().equals(SoundEvents.ARROW_SHOOT.getLocation())) {
            return;
        }
        Vec3 at = new Vec3(shot.getX(), shot.getY(), shot.getZ());
        Player shooter = level.getNearestPlayer(at.x, at.y, at.z, REACH, false);
        if (shooter == null || !shooter.isHolding(CombatContent.HEARTWOOD_OF_PALLAS.get())) {
            return;
        }
        event.setSound(HuntBolts.justLoosed(at, REACH) ? null
                : new SimpleSoundInstance(SpectacleContent.HEARTWOOD_LOOSE.get(), SoundSource.PLAYERS, ORDINARY, 1.08f, RandomSource.create(), at.x, at.y + 1.5, at.z));
    }

    private static float heard(boolean mine) {
        return mine ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
    }

    /** How long this player has been drawing Heartwood, or -1. */
    private static int drawn(Player player) {
        return player.isUsingItem() && player.getUseItem().is(CombatContent.HEARTWOOD_OF_PALLAS.get()) ? player.getTicksUsingItem() : -1;
    }

    private static Entity entity(int id) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(id);
    }

    /** A sound that goes where something goes, and dies in two ticks, without a click, when that is over. */
    private abstract static class Following extends AbstractTickableSoundInstance {

        final int id;
        final float loud;

        Following(SoundEvent sound, int id, Vec3 at, float loud) {
            super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.id = id;
            this.loud = loud;
            this.volume = loud;
            moveTo(at);
        }

        final void moveTo(Vec3 at) {
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        final void die() {
            this.volume *= 0.25f;
            if (this.volume < 0.1f * this.loud) {
                stop();
            }
        }
    }

    /** The wood while it is being drawn, or while it is held. */
    private static final class Bent extends Following {

        private int ticks;
        private boolean over;

        private Bent(Player holder, int ticks, float loud) {
            super(ticks == HOLD_FROM ? SpectacleContent.HEARTWOOD_HOLD.get() : SpectacleContent.HEARTWOOD_DRAW.get(), holder.getId(), holder.getEyePosition(), loud);
            this.ticks = ticks;
            this.looping = ticks == HOLD_FROM;
            this.delay = 0;
            if (this.looping) {
                this.volume = 0.3f * loud;
            }
        }

        @Override
        public void tick() {
            int now = entity(this.id) instanceof Player holder ? drawn(holder) : -1;
            // A pull that does not go on counting has begun again, and that one has its own sound. It happens when somebody lets go and pulls at once: the
            // server's word that they let go comes after the new pull has begun, and the game begins it a second time.
            this.over |= now <= this.ticks;
            if (this.over) {
                die();
                return;
            }
            this.ticks = now;
            this.volume = Math.min(this.loud, this.volume + 0.3f * this.loud);
            moveTo(entity(this.id).getEyePosition());
        }
    }

    /** A Hunt in the air. It waits where it was loosed until its arrow is here, and is gone when the Hunt is. */
    private static final class Flying extends Following {

        private Flying(int arrowId, Vec3 from, float loud) {
            super(SpectacleContent.HEARTWOOD_FLIGHT.get(), arrowId, from, loud);
        }

        @Override
        public void tick() {
            if (!HuntBolts.inTheAir(this.id)) {
                die();
                return;
            }
            Entity arrow = entity(this.id);
            if (arrow != null) {
                moveTo(arrow.position());
            }
        }
    }
}
