package com.ascension.startscreens.client.loading;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;

/**
 * Where {@code ascension_firstwindow} reaches this mod, by name and with plain Java types only: the two jars live in
 * different module layers. Renaming this class or its method breaks that jar ({@code SkyWindow.overlay}).
 *
 * <p>It is called before mods are constructed, and also when some mod failed to load, so nothing here may rely on this
 * mod's own setup having run.
 */
public final class FirstWindowBridge {
    private FirstWindowBridge() {
    }

    /**
     * @param opened {@link System#nanoTime} when the first window opened, so the stars keep their places
     * @param progress how far the light has come round
     * @param started called when this overlay draws, so the first window stops
     * @param finished called when loading is over, so its length is remembered for the next launch
     */
    @SuppressWarnings("unchecked")
    public static Supplier<LoadingOverlay> overlay(Supplier<?> minecraft, Supplier<?> reload, Consumer<Optional<Throwable>> done,
            long opened, DoubleSupplier progress, Runnable started, Runnable finished) {
        return () -> new FirstLightOverlay((Minecraft) minecraft.get(), (ReloadInstance) reload.get(), done, opened, progress,
                started, finished);
    }
}
