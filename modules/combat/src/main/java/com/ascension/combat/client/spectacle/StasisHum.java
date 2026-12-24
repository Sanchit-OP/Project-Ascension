package com.ascension.combat.client.spectacle;

import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The shimmer a statue gives off, for as long as it stands. */
final class StasisHum extends AbstractTickableSoundInstance {

    private static final float FULL = 0.7f;

    private final int entityId;

    StasisHum(int entityId, Vec3 at) {
        super(SpectacleContent.STASIS_HOLD.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.entityId = entityId;
        this.x = at.x;
        this.y = at.y + 1.0;
        this.z = at.z;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.05f;
    }

    @Override
    public void tick() {
        if (Statues.holds(this.entityId)) {
            this.volume = Math.min(FULL, this.volume + 0.07f);
        } else {
            this.volume -= 0.2f;
            if (this.volume <= 0.0f) {
                stop();
            }
        }
    }
}
