package com.ascension.compat.sable.mixin.propulsion;

import com.ascension.compat.sable.internal.ThrusterPlumes;
import com.ascension.compat.sable.internal.client.NozzleStep;
import dev.ryanhcode.sable.api.particle.ParticleSubLevelKickable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * How a puff of flame or smoke moves that came out of a ship's thruster (ADR-0039). It goes along with every step its ship takes on the
 * screen, less of each the older it is, so it trails behind evenly even when the ship's own movement stutters; the mod gave it the
 * ship's speed once and for good, and a puff then flew on past a ship that slowed down or was drawn late. It comes out of the nozzle
 * already on its way, instead of standing still for the first tick while the ship moves on.
 *
 * <p>And ships leave it alone. Sable carries every particle that touches a hull along with the ship, once for each time the particle
 * moves, and this one moves in up to a dozen small steps a tick, so a puff that brushed the hull shot up ahead of a climbing ship.
 */
@Mixin(targets = {
        "dev.propulsionteam.propulsionsimulated.particles.plume.PlumeParticle",
        "dev.propulsionteam.propulsionsimulated.particles.ion.IonParticle",
        "dev.propulsionteam.propulsionsimulated.particles.plasma.PlasmaParticle"}, remap = false)
public abstract class PlumePuffMixin extends Particle implements ParticleSubLevelKickable {

    @Shadow(remap = false)
    double dx;
    @Shadow(remap = false)
    double dy;
    @Shadow(remap = false)
    double dz;
    @Mutable
    @Shadow(remap = false)
    @Final
    private Vec3 inheritedVelocity;

    @Unique
    private NozzleStep ascension$nozzle;
    @Unique
    private double ascension$withTheShip;

    private PlumePuffMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ascension$alreadyOnItsWay(CallbackInfo ci) {
        ascension$nozzle = NozzleStep.burning();
        ascension$withTheShip = 1.0;
        if (ascension$nozzle != null) {
            // It came out some moment before this tick's end, and the air has held it back a little since.
            double age = ascension$nozzle.nextMoment();
            double kept = ThrusterPlumes.speedKept(level);
            inheritedVelocity = ascension$nozzle.now(level);
            setPos(x - inheritedVelocity.x * (1.0 - kept) * age, y - inheritedVelocity.y * (1.0 - kept) * age, z - inheritedVelocity.z * (1.0 - kept) * age);
            ascension$withTheShip = Math.pow(kept, age);
            xo = x - inheritedVelocity.x - dx * ThrusterPlumes.FIRST_STEP;
            yo = y - inheritedVelocity.y - dy * ThrusterPlumes.FIRST_STEP;
            zo = z - inheritedVelocity.z - dz * ThrusterPlumes.FIRST_STEP;
        }
    }

    @Override
    public boolean sable$shouldCareAboutIntersectingSubLevels() {
        return ascension$nozzle == null;
    }

    @Override
    public boolean sable$shouldKickFromTracking() {
        return true;
    }

    @Override
    public boolean sable$shouldCollideWithTrackingSubLevel() {
        return ascension$nozzle == null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ascension$leftBehindInTheAir(CallbackInfo ci) {
        if (ascension$nozzle != null) {
            ascension$withTheShip *= ThrusterPlumes.speedKept(level);
            inheritedVelocity = ascension$nozzle.now(level).scale(ascension$withTheShip);
        }
    }
}
