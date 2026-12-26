package com.ascension.compat.iris.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Repairs far land drawn over the ground in front of the player. When the game builds its screen buffers anew, Iris hangs the new
 * depth buffer on every framebuffer it owns, Distant Horizons' too. It gives that one its own depth back only when Distant Horizons
 * has a new depth texture, which it has not when the size stayed the same: from then on far and near land share one depth buffer that
 * they fill by different measures, and the far land wins until the shaders are loaded again. Here Iris forgets which texture it had
 * hung there, and so hangs it there again (ADR-0046).
 */
@Mixin(targets = "net.irisshaders.iris.compat.dh.DHCompatInternal", remap = false)
abstract class FarLandDepthMixin {

    @Shadow
    private int storedDepthTex;

    @Inject(method = "reconnectDHTextures", at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/compat/dh/DHCompatInternal;createDepthTex(II)V"))
    private void ascension$forgetDepth(int depthTexture, CallbackInfo callback) {
        this.storedDepthTex = -1;
    }
}
