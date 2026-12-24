package com.ascension.compat.sable.mixin.propulsion;

import com.ascension.compat.sable.internal.SteadySpeed;
import com.ascension.compat.sable.internal.client.PlumeSight;
import com.ascension.compat.sable.internal.ThrusterPlumes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves the making of a thruster's flames and smoke from the server to each client ({@link ThrusterPlumes}, ADR-0039). The mod's own
 * method does the work in both places; it only runs where the ship is drawn, so the puffs start at the nozzle one sees, and the server
 * no longer sends a packet to every player for every puff.
 *
 * <p>A client knows a ship's speed only from how far it moved in the last tick, and that is nothing in one tick and double in the next
 * whenever a packet comes late, so a puff takes the ship's {@link SteadySpeed}.
 */
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity")
public abstract class ThrusterPlumeMixin extends BlockEntity {

    @Shadow
    private Vec3 previousParticleNozzleWorld;
    @Shadow
    private Vec3 previousParticleExhaustWorld;
    @Shadow
    private Vec3 previousParticleNozzleVelocity;
    @Shadow
    private double particleEmissionCarry;

    @Unique
    private final SteadySpeed ascension$shipSpeed = new SteadySpeed();

    private ThrusterPlumeMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract boolean shouldEmitParticles();

    @Shadow
    protected abstract double getParticleBroadcastRange();

    @Shadow
    public abstract Vec3 getParticleDebugNozzlePositionLocal();

    @Shadow
    private void emitResolvedParticles(Level level, BlockPos pos, BlockState state) {
        throw new AssertionError();
    }

    @ModifyReturnValue(method = "sampleNozzleVelocity", at = @At("RETURN"))
    private Vec3 ascension$steadyShipSpeed(Vec3 now) {
        return level != null && level.isClientSide ? ascension$shipSpeed.next(now) : now;
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/propulsionteam/propulsionsimulated/content/thruster/AbstractThrusterBlockEntity;emitResolvedParticles("
                    + "Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private boolean ascension$noPuffsFromTheServer(@org.spongepowered.asm.mixin.injection.Coerce Object self, Level level, BlockPos pos, BlockState state) {
        return !ThrusterPlumes.onClient();
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Ldev/propulsionteam/propulsionsimulated/content/thruster/ThrusterSoundHooks;clientTick("
                    + "Ldev/propulsionteam/propulsionsimulated/content/thruster/AbstractThrusterBlockEntity;)V"))
    private void ascension$puffsWhereTheShipIsDrawn(CallbackInfo ci) {
        if (!ThrusterPlumes.onClient()) {
            return;
        }
        if (shouldEmitParticles()
                && PlumeSight.within(Sable.HELPER.projectOutOfSubLevel(level, getParticleDebugNozzlePositionLocal()), getParticleBroadcastRange())) {
            emitResolvedParticles(level, worldPosition, getBlockState());
        } else {
            // Otherwise the next puffs would be strung from where the nozzle was when it last burned.
            previousParticleNozzleWorld = null;
            previousParticleExhaustWorld = null;
            previousParticleNozzleVelocity = Vec3.ZERO;
            particleEmissionCarry = 0.0;
            ascension$shipSpeed.clear();
        }
    }
}
