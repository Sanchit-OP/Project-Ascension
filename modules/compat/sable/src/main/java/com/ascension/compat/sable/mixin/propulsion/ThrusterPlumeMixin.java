package com.ascension.compat.sable.mixin.propulsion;

import com.ascension.compat.sable.internal.ThrusterPlumes;
import com.ascension.compat.sable.internal.client.NozzleStep;
import com.ascension.compat.sable.internal.client.PlumeSight;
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
 * <p>The mod also strings a tick's puffs along the way the nozzle came, at the ship's speed. Here they are made as if the ship stood
 * still, and each puff then follows its ship by itself ({@link NozzleStep}).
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
    private NozzleStep ascension$nozzle;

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
    private Vec3 ascension$puffsFollowTheShipThemselves(Vec3 speed) {
        return level != null && level.isClientSide ? Vec3.ZERO : speed;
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
        Vec3 aboard = getParticleDebugNozzlePositionLocal();
        Vec3 nozzle = Sable.HELPER.projectOutOfSubLevel(level, aboard);
        if (shouldEmitParticles() && PlumeSight.within(nozzle, getParticleBroadcastRange())) {
            if (ascension$nozzle == null || !ascension$nozzle.isAt(aboard)) {
                ascension$nozzle = new NozzleStep(aboard);
            }
            previousParticleNozzleWorld = nozzle;
            previousParticleNozzleVelocity = Vec3.ZERO;
            ascension$nozzle.burn(() -> emitResolvedParticles(level, worldPosition, getBlockState()));
        } else {
            previousParticleNozzleWorld = null;
            previousParticleExhaustWorld = null;
            previousParticleNozzleVelocity = Vec3.ZERO;
            particleEmissionCarry = 0.0;
        }
    }
}
