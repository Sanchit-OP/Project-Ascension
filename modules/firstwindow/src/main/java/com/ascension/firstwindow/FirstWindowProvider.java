package com.ascension.firstwindow;

import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What FML talks to: a guard that owns no graphics, and passes every call to the window in use.
 *
 * <p>Nothing in FML or ModLauncher catches an error thrown from here, so one that got out would stop the game from
 * starting. That is why this class touches no LWJGL type, and why every step of ours runs inside a catch of
 * {@link Throwable}. The windows, in order: ours; NeoForge's own; Minecraft's plain one. Each takes over from the one
 * before it, for good, for the rest of this launch.
 *
 * <p>Once Minecraft holds our window ({@link #setupMinecraftWindow}), a window can no longer be swapped. An error after
 * that only stops our drawing, and the rest of loading is shown by Minecraft's own overlay.
 */
public final class FirstWindowProvider implements ImmediateWindowProvider {
    /** The value of {@code earlyWindowProvider} in {@code config/fml.toml} that chooses this window. */
    public static final String NAME = "ascension";

    private static final String NEOFORGES = "fmlearlywindow";
    private static final Logger LOG = LoggerFactory.getLogger("AscensionFirstWindow");

    private String[] arguments = new String[0];
    private ModuleLayer gameLayer;
    private boolean handedOver;
    /** Ours while it works; null once it has failed or was never opened. */
    private SkyWindow ours;
    /** The window in use when it is not ours. */
    private ImmediateWindowProvider theirs;
    private Runnable theirTick = () -> { };

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Runnable initialize(String[] args) {
        arguments = args;
        try {
            Optional<String> reason = Launches.reasonToStandAside();
            if (reason.isPresent()) {
                LOG.info("Not opening our loading window: {}. NeoForge's is used.", reason.get());
                switchToNeoForges();
            } else {
                long begin = System.nanoTime();
                Launches.opening();
                ours = new SkyWindow();
                ours.open(args);
                LOG.info("Our loading window is open ({} ms)", (System.nanoTime() - begin) / 1_000_000);
            }
        } catch (Throwable error) {
            oursFailed("while starting", error);
        }
        return this::periodicTick;
    }

    @Override
    public void periodicTick() {
        if (ours != null) {
            try {
                ours.tick();
            } catch (Throwable error) {
                oursFailed("while drawing", error);
            }
        } else {
            theirTick.run();
        }
    }

    @Override
    public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title, LongSupplier monitor) {
        if (ours != null) {
            try {
                long window = ours.handOver(title);
                handedOver = true;
                return window;
            } catch (Throwable error) {
                oursFailed("while handing the window to Minecraft", error);
            }
        }
        handedOver = true;
        return theirs.setupMinecraftWindow(width, height, title, monitor);
    }

    @Override
    public boolean positionWindow(Optional<Object> monitor, IntConsumer width, IntConsumer height, IntConsumer x, IntConsumer y) {
        return ours != null ? ours.position(width, height, x, y) : theirs.positionWindow(monitor, width, height, x, y);
    }

    @Override
    public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        if (ours != null) {
            ours.framebufferSize(width, height);
        } else {
            theirs.updateFramebufferSize(width, height);
        }
    }

    @Override
    public <T> Supplier<T> loadingOverlay(Supplier<?> mc, Supplier<?> reload, Consumer<Optional<Throwable>> done, boolean fade) {
        if (ours != null) {
            try {
                return ours.overlay(gameLayer, mc, reload, done, fade);
            } catch (Throwable error) {
                oursFailed("while preparing the second part of loading", error);
            }
        }
        return theirs.loadingOverlay(mc, reload, done, fade);
    }

    @Override
    public void updateModuleReads(ModuleLayer layer) {
        gameLayer = layer;
        if (theirs != null) {
            theirs.updateModuleReads(layer);
        }
    }

    @Override
    public String getGLVersion() {
        return ours != null ? ours.glVersion() : theirs.getGLVersion();
    }

    /** FML could not go on. NeoForge's window owns the message box players and helpers know, so it says it. */
    @Override
    public void crash(String message) {
        closeOurs();
        if (theirs == null) {
            theirs = findNeoForges();
        }
        theirs.crash(message);
    }

    private void oursFailed(String when, Throwable error) {
        if (handedOver) {
            LOG.error("Our loading window failed {}. Minecraft already holds the window, so Minecraft's own loading"
                    + " screen shows the rest.", when, error);
            SkyWindow broken = ours;
            ours = null;
            theirs = new PlainWindow(broken.glVersion());
            if (gameLayer != null) {
                theirs.updateModuleReads(gameLayer);
            }
            try {
                broken.stopDrawing();
            } catch (Throwable second) {
                LOG.warn("Our loading window did not let go of its pictures", second);
            }
            return;
        }
        LOG.error("Our loading window failed {}. NeoForge's takes over.", when, error);
        closeOurs();
        switchToNeoForges();
    }

    private void closeOurs() {
        SkyWindow broken = ours;
        ours = null;
        if (broken != null) {
            try {
                broken.close();
            } catch (Throwable error) {
                LOG.warn("Our loading window did not close cleanly", error);
            }
        }
    }

    private void switchToNeoForges() {
        theirs = findNeoForges();
        try {
            theirTick = theirs.initialize(arguments);
        } catch (Throwable error) {
            LOG.error("NeoForge's loading window failed as well. Minecraft opens its own plain window.", error);
            theirs = new PlainWindow(null);
            theirTick = () -> { };
        }
        if (gameLayer != null) {
            theirs.updateModuleReads(gameLayer);
        }
    }

    private static ImmediateWindowProvider findNeoForges() {
        try {
            return ServiceLoader.load(FirstWindowProvider.class.getModule().getLayer(), ImmediateWindowProvider.class).stream()
                    .map(ServiceLoader.Provider::get)
                    .filter(provider -> NEOFORGES.equals(provider.name()))
                    .findFirst()
                    .orElseGet(() -> new PlainWindow(null));
        } catch (Throwable error) {
            LOG.error("NeoForge's loading window could not be found", error);
            return new PlainWindow(null);
        }
    }
}
