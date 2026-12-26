package com.ascension.compat.iris.mixin;

import com.ascension.compat.iris.internal.ShadowPace;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Camera;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a frame use the shadow map that is already there ({@link ShadowPace}, ADR-0046): it is then neither cleared nor drawn. Iris
 * itself goes the same way when the player sets the shadow distance to nought, so nothing after it expects a new one.
 */
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class ShadowPaceMixin {

    private static final String FRAME_BEGINS = "Lnet/irisshaders/iris/uniforms/FrameUpdateNotifier;onNewFrame()V";

    @Inject(method = "beginLevelRendering", at = @At("HEAD"))
    private void ascension$decide(CallbackInfo callback) {
        ShadowPace.frame(this);
    }

    /** The map's depth. */
    @WrapWithCondition(method = "beginLevelRendering", slice = @Slice(to = @At(value = "INVOKE", target = FRAME_BEGINS)),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clear(IZ)V"))
    private boolean ascension$keepDepth(int mask, boolean checkError) {
        return !ShadowPace.kept();
    }

    /** Its colours, which tint light behind coloured glass in some packs. */
    @WrapWithCondition(method = "beginLevelRendering", slice = @Slice(to = @At(value = "INVOKE", target = FRAME_BEGINS)),
            at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/targets/ClearPass;execute(Lorg/joml/Vector4f;)V"))
    private boolean ascension$keepColours(@Coerce Object pass, Vector4f fog) {
        return !ShadowPace.kept();
    }

    @WrapWithCondition(method = "renderShadows", at = @At(value = "INVOKE",
            target = "Lnet/irisshaders/iris/shadows/ShadowRenderer;renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V"))
    private boolean ascension$keepShadows(@Coerce Object renderer, @Coerce Object level, Camera camera) {
        return !ShadowPace.kept();
    }
}
