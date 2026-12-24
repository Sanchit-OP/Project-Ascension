package com.ascension.compat.sable.mixin.propulsion;

import com.ascension.compat.sable.internal.ThrusterPlumes;
import dev.ryanhcode.sable.api.particle.ParticleSubLevelKickable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Three corrections to a puff of flame or smoke (ADR-0039). It comes out of the nozzle already on its way, instead of standing still for
 * the first tick while the ship moves on, which made a fast ship's flames tremble twenty times a second. And it loses the ship's speed in
 * the air, instead of flying along beside the ship for its whole life and overtaking it as soon as the ship slows down.
 *
 * <p>The third: ships leave it alone. Sable carries every particle that touches a hull along with the ship, once for each time the
 * particle moves, and this one moves in up to a dozen small steps a tick; on top of that it has the ship's speed already. So a puff
 * that brushed the hull shot up ahead of a climbing ship, several times as fast.
 */
@Mixin(targets = {
        "dev.propulsionteam.propulsionsimulated.particles.plume.PlumeParticle",
        "dev.propulsionteam.propulsionsimulated.particles.ion.IonParticle",
        "dev.propulsionteam.propulsionsimulated.particles.plasma.PlasmaParticle"})
public abstract class PlumePuffMixin extends Particle implements ParticleSubLevelKickable {

    @Shadow
    double dx;
    @Shadow
    double dy;
    @Shadow
    double dz;
    @Mutable
    @Shadow
    @Final
    private Vec3 inheritedVelocity;

    private PlumePuffMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ascension$alreadyOnItsWay(CallbackInfo ci) {
        if (ThrusterPlumes.onClient()) {
            xo = x - inheritedVelocity.x - dx * ThrusterPlumes.FIRST_STEP;
            yo = y - inheritedVelocity.y - dy * ThrusterPlumes.FIRST_STEP;
            zo = z - inheritedVelocity.z - dz * ThrusterPlumes.FIRST_STEP;
        }
    }

    @Override
    public boolean sable$shouldCareAboutIntersectingSubLevels() {
        return !ThrusterPlumes.onClient();
    }

    @Override
    public boolean sable$shouldKickFromTracking() {
        return true;
    }

    @Override
    public boolean sable$shouldCollideWithTrackingSubLevel() {
        return !ThrusterPlumes.onClient();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ascension$leftBehindInTheAir(CallbackInfo ci) {
        if (ThrusterPlumes.onClient()) {
            inheritedVelocity = inheritedVelocity.scale(ThrusterPlumes.speedKept(level));
        }
    }
}
