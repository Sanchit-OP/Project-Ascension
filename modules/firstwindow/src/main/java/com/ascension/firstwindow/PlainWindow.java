package com.ascension.firstwindow;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider;

/**
 * No early window at all: Minecraft opens its own and shows its own loading screen.
 *
 * <p>The last resort, and what FML itself does when a provider is missing. FML's version of this is private, so this one
 * calls the same public methods of NeoForge's {@code NoVizFallback}, by name, because they live in the game's layer.
 */
final class PlainWindow implements ImmediateWindowProvider {
    private static final String FALLBACK = "net.neoforged.neoforge.client.loading.NoVizFallback";

    /** Set when Minecraft already holds a window we opened, whose version {@code NoVizFallback} cannot know. */
    private final String knownVersion;
    private Class<?> fallback;

    PlainWindow(String knownVersion) {
        this.knownVersion = knownVersion;
    }

    @Override
    public String name() {
        return "ascension_plain";
    }

    @Override
    public Runnable initialize(String[] arguments) {
        return () -> { };
    }

    @Override
    public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
    }

    @Override
    public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title, LongSupplier monitor) {
        return this.<LongSupplier>call("windowHandoff", width, height, title, monitor).getAsLong();
    }

    @Override
    public boolean positionWindow(Optional<Object> monitor, IntConsumer width, IntConsumer height, IntConsumer x, IntConsumer y) {
        return false;
    }

    @Override
    public <T> Supplier<T> loadingOverlay(Supplier<?> mc, Supplier<?> reload, Consumer<Optional<Throwable>> done, boolean fade) {
        return call("loadingOverlay", mc, reload, done, fade);
    }

    @Override
    public void updateModuleReads(ModuleLayer layer) {
        layer.findModule("neoforge").ifPresent(module -> {
            getClass().getModule().addReads(module);
            fallback = Class.forName(module, FALLBACK);
        });
    }

    @Override
    public void periodicTick() {
    }

    @Override
    public String getGLVersion() {
        return knownVersion != null ? knownVersion : this.<String>call("glVersion");
    }

    @Override
    public void crash(String message) {
    }

    @SuppressWarnings("unchecked")
    private <T> T call(String name, Object... arguments) {
        try {
            for (Method method : fallback.getMethods()) {
                if (method.getName().equals(name)) {
                    return (T) method.invoke(null, arguments);
                }
            }
            throw new NoSuchMethodException(FALLBACK + "." + name);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Minecraft's plain window is not reachable", error);
        }
    }
}
