package com.ascension.compat.sable.mixin;

import com.ascension.compat.sable.internal.ShipPace;
import dev.ryanhcode.sable.network.client.ClientSableInterpolationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keeps the clock that ships are drawn by away from the newest packet ({@link ShipPace}, ADR-0041). */
@Mixin(value = ClientSableInterpolationState.class, remap = false)
public abstract class ShipPaceMixin {

    @Shadow(remap = false)
    private double mostRecentTick;

    @ModifyArg(method = "tick", index = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(DDD)D"))
    private double ascension$inTheMiddle(double clock) {
        return ShipPace.held(clock, mostRecentTick);
    }
}
