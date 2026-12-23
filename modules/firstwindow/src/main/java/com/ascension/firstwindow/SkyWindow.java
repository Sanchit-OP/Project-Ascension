package com.ascension.firstwindow;

import com.ascension.firstwindow.sky.Frame;
import com.ascension.firstwindow.sky.GlState;
import com.ascension.firstwindow.sky.SkyPainter;
import java.lang.reflect.InvocationTargetException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.neoforged.fml.loading.FMLConfig;
import net.neoforged.fml.loading.FMLConfig.ConfigValue;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Our own window: opened on the main thread, painted by one thread of its own, then handed to Minecraft.
 *
 * <p>Only the main thread may open, close or poll a window, and FML calls back on it just once or twice before Minecraft
 * starts. So the painting thread never throws an error away: it remembers it, shows a plain dark window from then on, and
 * the next call on the main thread reports it to {@link FirstWindowProvider}, which brings in NeoForge's window.
 *
 * <p>After {@link #handOver} the graphics context belongs to Minecraft's thread. We then paint only when FML asks for a
 * frame, and put back every piece of OpenGL state we touch.
 */
final class SkyWindow {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionFirstWindow");
    /** Newest first, as NeoForge tries them, so the game gets the same OpenGL version either way. */
    private static final int[][] GL_VERSIONS = {{4, 6}, {4, 5}, {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0}, {3, 3}, {3, 2}};
    private static final int FRAME_MILLIS = 33;
    /** Frames drawn before the launch counts as past the point where a graphics driver would have crashed. */
    private static final int SAFE_FRAMES = 30;
    private static final String OVERLAY_MODULE = "ascension_startscreens";
    private static final String OVERLAY_BRIDGE = "com.ascension.startscreens.client.loading.FirstWindowBridge";

    private final long begin = System.nanoTime();
    private final LoadingProgress progress = new LoadingProgress(Launches.folder(), begin);
    private final CompletableFuture<Void> firstClear = new CompletableFuture<>();
    private final CompletableFuture<Void> firstFrame = new CompletableFuture<>();
    private ScheduledExecutorService thread;
    private volatile ScheduledFuture<?> painting;
    private volatile Throwable error;

    private long window;
    private String glVersion;
    private int x;
    private int y;
    private int width;
    private int height;
    private volatile int pixelsWide;
    private volatile int pixelsHigh;

    private SkyPainter painter;
    private boolean minecraftHoldsIt;
    private boolean stopped;
    private long nextFrame;
    private int frames;
    private long paintNanos;

    // --- opening, on the main thread ---------------------------------------------------------------------------------

    void open(String[] arguments) throws Exception {
        width = Arguments.number(arguments, "width", FMLConfig.getIntConfigValue(ConfigValue.EARLY_WINDOW_WIDTH));
        height = Arguments.number(arguments, "height", FMLConfig.getIntConfigValue(ConfigValue.EARLY_WINDOW_HEIGHT));
        FMLConfig.updateConfig(ConfigValue.EARLY_WINDOW_WIDTH, width);
        FMLConfig.updateConfig(ConfigValue.EARLY_WINDOW_HEIGHT, height);
        boolean maximized = Arguments.has(arguments, "earlywindow.maximized")
                || FMLConfig.getBoolConfigValue(ConfigValue.EARLY_WINDOW_MAXIMIZED);
        BreakOnPurpose.at("start");

        if (!GLFW.glfwInit()) {
            throw new IllegalStateException("GLFW did not start");
        }
        createWindow(arguments);
        BreakOnPurpose.at("kill");
        place(maximized);
        setIcon();
        GLFW.glfwSetFramebufferSizeCallback(window, (w, wide, high) -> {
            if (wide > 0 && high > 0) {
                pixelsWide = wide;
                pixelsHigh = high;
            }
        });
        GLFW.glfwSetWindowPosCallback(window, (w, left, top) -> {
            x = left;
            y = top;
        });
        GLFW.glfwSetWindowSizeCallback(window, (w, wide, high) -> {
            if (wide > 0 && high > 0) {
                width = wide;
                height = high;
            }
        });

        thread = Executors.newSingleThreadScheduledExecutor(work -> {
            Thread made = new Thread(work, "Ascension first window");
            made.setDaemon(true);
            return made;
        });
        thread.execute(this::beginPainting);
        firstClear.get(5, TimeUnit.SECONDS);          // a dark window, never a white one
        GLFW.glfwShowWindow(window);
        GLFW.glfwPollEvents();
    }

    private void createWindow(String[] arguments) {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_NATIVE_CONTEXT_API);
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        String version = Arguments.text(arguments, "fml.mcVersion", null);
        if (version != null) {                         // how Linux desktops group the window, as Minecraft names it
            GLFW.glfwWindowHintString(GLFW.GLFW_X11_CLASS_NAME, "Minecraft* " + version);
            GLFW.glfwWindowHintString(GLFW.GLFW_X11_INSTANCE_NAME, "Minecraft* " + version);
        }
        List<String> skipped = FMLConfig.getListConfigValue(ConfigValue.EARLY_WINDOW_SKIP_GL_VERSIONS);
        for (int[] wanted : GL_VERSIONS) {
            if (skipped.contains(wanted[0] + "." + wanted[1])) {
                continue;
            }
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, wanted[0]);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, wanted[1]);
            window = GLFW.glfwCreateWindow(width, height, "Project Ascension", 0L, 0L);
            GLFW.glfwGetError(null);                   // a refused version is expected, not an error to leave behind
            if (window != 0L) {
                glVersion = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_CONTEXT_VERSION_MAJOR) + "."
                        + GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_CONTEXT_VERSION_MINOR);
                return;
            }
        }
        throw new IllegalStateException("No window could be made with any OpenGL version from 4.6 to 3.2");
    }

    private void place(boolean maximized) {
        long monitor = GLFW.glfwGetPrimaryMonitor();
        GLFWVidMode mode = monitor == 0L ? null : GLFW.glfwGetVideoMode(monitor);
        int[] a = new int[1];
        int[] b = new int[1];
        if (maximized) {
            GLFW.glfwMaximizeWindow(window);
        }
        GLFW.glfwGetWindowSize(window, a, b);
        width = a[0];
        height = b[0];
        if (mode != null && !maximized) {
            GLFW.glfwGetMonitorPos(monitor, a, b);
            GLFW.glfwSetWindowPos(window, a[0] + (mode.width() - width) / 2, b[0] + (mode.height() - height) / 2);
        }
        GLFW.glfwGetWindowPos(window, a, b);
        x = a[0];
        y = b[0];
        GLFW.glfwGetFramebufferSize(window, a, b);
        pixelsWide = Math.max(1, a[0]);
        pixelsHigh = Math.max(1, b[0]);
        GLFW.glfwGetError(null);
    }

    /** The dawn letter of our name, until Minecraft sets its own icon. Drawn, not loaded: 32 pixels need no file. */
    private void setIcon() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer pixels = stack.malloc(Icon.SIZE * Icon.SIZE * 4);
            Icon.paint(pixels);
            GLFW.glfwSetWindowIcon(window, GLFWImage.malloc(1, stack).put(0,
                    GLFWImage.malloc(stack).set(Icon.SIZE, Icon.SIZE, pixels)));
        }
        GLFW.glfwGetError(null);
    }

    // --- painting, on our own thread ---------------------------------------------------------------------------------

    private void beginPainting() {
        try {
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            GLFW.glfwSwapInterval(1);
            clear();
            firstClear.complete(null);
            LOG.info("OpenGL {} on {}", GL32C.glGetString(GL32C.GL_VERSION), GL32C.glGetString(GL32C.GL_RENDERER));
            BreakOnPurpose.at("shader");
            painter = new SkyPainter();
            painter.open();
            paint();
            int code = GL32C.glGetError();
            if (code != GL32C.GL_NO_ERROR) {
                throw new IllegalStateException("OpenGL reported error 0x" + Integer.toHexString(code));
            }
            firstFrame.complete(null);
        } catch (Throwable failure) {
            remember(failure);
        }
        painting = thread.scheduleAtFixedRate(this::paintOrStayDark, FRAME_MILLIS, FRAME_MILLIS, TimeUnit.MILLISECONDS);
    }

    private void paintOrStayDark() {
        try {
            if (error == null) {
                if (frames == 60) {
                    BreakOnPurpose.at("draw");
                }
                paint();
                if (frames == SAFE_FRAMES) {
                    Launches.opened();
                }
                return;
            }
        } catch (Throwable failure) {
            remember(failure);
        }
        try {
            clear();
        } catch (Throwable hopeless) {
            painting.cancel(false);
        }
    }

    private void remember(Throwable failure) {
        if (error == null) {
            LOG.warn("Our loading window can no longer draw; it stays dark until the main thread can replace it", failure);
            error = failure;
        }
        firstClear.complete(null);
        firstFrame.completeExceptionally(failure);
    }

    private void clear() {
        GL32C.glBindFramebuffer(GL32C.GL_FRAMEBUFFER, 0);
        GL32C.glClearColor(0.008F, 0.012F, 0.027F, 1.0F);
        GL32C.glClear(GL32C.GL_COLOR_BUFFER_BIT);
        GLFW.glfwSwapBuffers(window);
    }

    private void paint() {
        long start = System.nanoTime();
        progress.sample(start);
        GL32C.glViewport(0, 0, pixelsWide, pixelsHigh);
        painter.draw(pixelsWide, pixelsHigh, frame(start), 1);
        paintNanos += System.nanoTime() - start;
        frames++;
        GLFW.glfwSwapBuffers(window);
    }

    private Frame frame(long now) {
        double seconds = (now - begin) / 1e9;
        return Frame.loading(progress.at(now), seconds);
    }

    // --- Minecraft takes the window, on the main thread --------------------------------------------------------------

    void tick() throws Exception {
        if (error != null) {
            throw new IllegalStateException("The painting thread failed", error);
        }
        if (!minecraftHoldsIt) {
            GLFW.glfwPollEvents();
            return;
        }
        long now = System.nanoTime();
        if (stopped || now < nextFrame) {
            return;
        }
        nextFrame = now + TimeUnit.MILLISECONDS.toNanos(16);
        GLFW.glfwPollEvents();
        BreakOnPurpose.at("late");
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var wide = stack.mallocInt(1);
            var high = stack.mallocInt(1);
            GLFW.glfwGetFramebufferSize(window, wide, high);
            if (wide.get(0) > 0 && high.get(0) > 0) {
                pixelsWide = wide.get(0);
                pixelsHigh = high.get(0);
            }
        }
        GlState before = GlState.save();
        try {
            GL32C.glBindFramebuffer(GL32C.GL_FRAMEBUFFER, 0);
            paint();
        } finally {
            before.restore();
        }
    }

    long handOver(Supplier<String> title) throws Exception {
        firstFrame.get(15, TimeUnit.SECONDS);
        if (error != null) {
            throw new IllegalStateException("The painting thread failed", error);
        }
        BreakOnPurpose.at("handover");
        releaseContext(false);
        LOG.info("Minecraft takes the window after {} ms: {} frames, {} ms of our thread each",
                (System.nanoTime() - begin) / 1_000_000, frames, String.format("%.2f", paintNanos / 1e6 / Math.max(1, frames)));
        GLFW.glfwMakeContextCurrent(window);
        GLFW.glfwSetWindowTitle(window, title.get());
        GLFW.glfwSwapInterval(0);
        freeCallbacks();
        minecraftHoldsIt = true;
        return window;
    }

    /** Stops our thread and waits for it, so the context can move to the caller's. */
    private void releaseContext(boolean closing) throws Exception {
        if (painting != null) {
            painting.cancel(false);
        }
        thread.submit(() -> {
            if (closing && painter != null) {
                painter.close();
            }
            GL.setCapabilities(null);
            GLFW.glfwMakeContextCurrent(0L);
        }).get(5, TimeUnit.SECONDS);
        thread.shutdown();
    }

    private void freeCallbacks() {
        var size = GLFW.glfwSetFramebufferSizeCallback(window, null);
        var moved = GLFW.glfwSetWindowPosCallback(window, null);
        var resized = GLFW.glfwSetWindowSizeCallback(window, null);
        if (size != null) {
            size.free();
        }
        if (moved != null) {
            moved.free();
        }
        if (resized != null) {
            resized.free();
        }
    }

    /** Takes the window away again. Only before Minecraft holds it. */
    void close() throws Exception {
        Launches.opened();                             // we are here to report the failure, so it was no driver crash
        if (window == 0L) {
            return;
        }
        GLFW.glfwHideWindow(window);
        if (thread != null) {
            releaseContext(true);                      // if the thread hangs, this throws and the hidden window is left
        }
        freeCallbacks();
        GLFW.glfwDestroyWindow(window);
        window = 0L;
    }

    /** We never draw again: the overlay has taken over, or we failed after Minecraft took the window. */
    void stopDrawing() {
        if (!stopped) {
            stopped = true;
            if (minecraftHoldsIt && GLFW.glfwGetCurrentContext() == window) {
                painter.close();                       // gives back about 10 MB of graphics memory
            }
        }
    }

    // --- what FML asks -----------------------------------------------------------------------------------------------

    String glVersion() {
        return glVersion;
    }

    boolean position(IntConsumer wide, IntConsumer high, IntConsumer left, IntConsumer top) {
        wide.accept(width);
        high.accept(height);
        left.accept(x);
        top.accept(y);
        return true;
    }

    void framebufferSize(IntConsumer wide, IntConsumer high) {
        wide.accept(pixelsWide);
        high.accept(pixelsHigh);
    }

    /**
     * The second part of loading is a Minecraft overlay, so it lives in the ascension-startscreens mod. The two jars know
     * each other only by this name and by plain Java types; without the mod, Minecraft's own overlay is used.
     */
    @SuppressWarnings("unchecked")
    <T> Supplier<T> overlay(ModuleLayer game, Supplier<?> mc, Supplier<?> reload, Consumer<Optional<Throwable>> done, boolean fade)
            throws Throwable {
        BreakOnPurpose.at("overlay");
        Module module = game.findModule(OVERLAY_MODULE)
                .orElseThrow(() -> new IllegalStateException(OVERLAY_MODULE + " is not installed"));
        getClass().getModule().addReads(module);
        Class<?> bridge = Class.forName(module, OVERLAY_BRIDGE);
        if (bridge == null) {
            throw new ClassNotFoundException(OVERLAY_BRIDGE);
        }
        DoubleSupplier current = () -> progress.at(System.nanoTime());
        Runnable started = this::stopDrawing;
        Runnable finished = () -> progress.finished(System.nanoTime());
        try {
            return (Supplier<T>) bridge.getMethod("overlay", Supplier.class, Supplier.class, Consumer.class, long.class,
                            DoubleSupplier.class, Runnable.class, Runnable.class)
                    .invoke(null, mc, reload, done, begin, current, started, finished);
        } catch (InvocationTargetException wrapped) {
            throw wrapped.getCause();
        }
    }
}
