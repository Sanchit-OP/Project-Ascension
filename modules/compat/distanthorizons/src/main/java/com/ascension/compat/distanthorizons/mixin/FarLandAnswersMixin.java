package com.ascension.compat.distanthorizons.mixin;

import com.ascension.compat.distanthorizons.internal.UnpackingThread;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * On a server, Distant Horizons asks for the far land piece by piece, up to seventy a second and without end, and unpacks each answer on the thread that draws
 * the game: 13 to 17 in a hundred of every frame at a real base (2026-12-26, docs/technical/performance-log.md). Here the unpacking moves to a thread of its
 * own (ADR-0046). What happens to a piece afterwards was made for other threads already: in a single-player world it always comes from one.
 */
@Mixin(targets = "com.seibel.distanthorizons.core.multiplayer.client.AbstractFullDataNetworkRequestQueue", remap = false)
abstract class FarLandAnswersMixin {

    @Redirect(method = "sendNextRequest", require = 0, remap = false,
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;handle(Ljava/util/function/BiFunction;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> ascension$unpackElsewhere(CompletableFuture<?> answer, BiFunction<? super Object, Throwable, ?> unpack) {
        return answer.handleAsync(unpack, UnpackingThread.EXECUTOR);
    }
}
