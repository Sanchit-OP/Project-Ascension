package com.ascension.startscreens.client.dev;

import com.ascension.startscreens.client.StartScreens;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays a written list of steps in a real client, so these screens are checked with nobody at the keyboard.
 *
 * <p>Create {@code start-screen-checks.txt} in the game folder, one step a line; it is deleted when read, so it arms one
 * run. Without it nothing is registered. Everything is logged with the tag {@code [start-screens]}. The steps are listed
 * in {@code docs/technical/start-screens.md} section 9.
 */
public final class StartScreenChecks {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");
    private static final String TAG = "[start-screens] ";
    private static final int PATIENCE = 20 * 120;

    private final Minecraft minecraft = Minecraft.getInstance();
    private final Deque<String> steps;
    private int pause;
    private int waited;

    private StartScreenChecks(List<String> steps) {
        this.steps = new ArrayDeque<>(steps);
    }

    public static void register(IEventBus bus) {
        Path file = FMLPaths.GAMEDIR.get().resolve("start-screen-checks.txt");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file).stream().map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#")).toList();
            Files.delete(file);
            StartScreenChecks checks = new StartScreenChecks(lines);
            bus.addListener((ClientTickEvent.Post event) -> checks.tick());
        } catch (IOException error) {
            LOG.error(TAG + "could not read the steps", error);
        }
    }

    private void tick() {
        if (pause > 0) {
            pause--;
            return;
        }
        if (steps.isEmpty()) {
            return;
        }
        String[] words = steps.peek().split(" ", 2);
        String rest = words.length > 1 ? words[1] : "";
        try {
            if (!run(words[0], rest)) {
                if (++waited < PATIENCE) {
                    return;
                }
                LOG.error(TAG + "FAIL gave up on '{}' at {}", steps.peek(), screenName());
            }
        } catch (RuntimeException error) {
            LOG.error(TAG + "FAIL '{}'", steps.peek(), error);
        }
        waited = 0;
        steps.poll();
    }

    /** @return false to try the same step again at the next tick */
    private boolean run(String step, String rest) {
        switch (step) {
            case "wait" -> pause = Integer.parseInt(rest);
            case "title" -> {
                return minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null;
            }
            case "until" -> {
                return minecraft.getOverlay() == null && screenName().contains(rest);
            }
            case "inworld" -> {
                return minecraft.level != null && minecraft.player != null && minecraft.screen == null;
            }
            case "say" -> LOG.info(TAG + "{}", rest);
            case "screen" -> LOG.info(TAG + "screen {} at {}x{} gui {}", screenName(), minecraft.getWindow().getWidth(),
                    minecraft.getWindow().getHeight(), minecraft.getWindow().getGuiScale());
            case "list" -> widgets(minecraft.screen).forEach(widget -> LOG.info(TAG + "  {} '{}' {},{} {}x{}{}{}",
                    widget.getClass().getSimpleName(), widget.getMessage().getString(), widget.getX(), widget.getY(),
                    widget.getWidth(), widget.getHeight(), widget.active ? "" : " inactive", widget.visible ? "" : " hidden"));
            case "inside" -> inside();
            case "focus" -> LOG.info(TAG + "focus on {}", focused());
            case "size" -> {
                String[] size = rest.split(" ");
                minecraft.getWindow().setWindowed(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
            }
            case "gui" -> {
                minecraft.options.guiScale().set(Integer.parseInt(rest));
                minecraft.resizeDisplay();
            }
            case "click" -> click(rest);
            case "point" -> point(rest);
            case "press" -> press();
            case "key" -> {
                for (String key : rest.split(" ")) {
                    int code = InputConstants.getKey("key.keyboard." + key).getValue();
                    minecraft.keyboardHandler.keyPress(minecraft.getWindow().getWindow(), code, 0, 1, 0);
                    minecraft.keyboardHandler.keyPress(minecraft.getWindow().getWindow(), code, 0, 0, 0);
                }
            }
            case "world" -> minecraft.createWorldOpenFlows().openWorld(rest, () -> LOG.error(TAG + "FAIL no world {}", rest));
            case "shot" -> shot(rest);
            case "fail" -> StartScreens.fail(new IllegalStateException("on purpose"));
            case "quit" -> minecraft.stop();
            default -> LOG.error(TAG + "FAIL unknown step '{}'", step);
        }
        return true;
    }

    /** Moves the game's own mouse onto a widget. With {@code press} this is what a hand does, and what a mod that listens to the mouse itself (Essential) hears. */
    private void point(String text) {
        for (AbstractWidget widget : widgets(minecraft.screen)) {
            if (widget.visible && widget.getMessage().getString().contains(text)) {
                double scale = minecraft.getWindow().getGuiScale();
                mouse("onMove", new Class<?>[] {long.class, double.class, double.class}, minecraft.getWindow().getWindow(),
                        (widget.getX() + widget.getWidth() / 2.0) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale);
                return;
            }
        }
        LOG.error(TAG + "FAIL nothing called '{}' to point at on {}", text, screenName());
    }

    private void press() {
        Class<?>[] kinds = {long.class, int.class, int.class, int.class};
        long window = minecraft.getWindow().getWindow();
        mouse("onPress", kinds, window, 0, 1, 0);
        mouse("onPress", kinds, window, 0, 0, 0);
        LOG.info(TAG + "press -> {}", screenName());
    }

    private void mouse(String name, Class<?>[] kinds, Object... values) {
        try {
            var method = net.minecraft.client.MouseHandler.class.getDeclaredMethod(name, kinds);
            method.setAccessible(true);
            method.invoke(minecraft.mouseHandler, values);
        } catch (ReflectiveOperationException error) {
            LOG.error(TAG + "FAIL the mouse", error);
        }
    }

    private void click(String text) {
        for (AbstractWidget widget : widgets(minecraft.screen)) {
            if (widget.visible && widget.active && widget.getMessage().getString().contains(text)) {
                double x = widget.getX() + widget.getWidth() / 2.0;
                double y = widget.getY() + widget.getHeight() / 2.0;
                Screen before = minecraft.screen;
                boolean taken = before.mouseClicked(x, y, 0);
                before.mouseReleased(x, y, 0);
                LOG.info(TAG + "click '{}' {} -> {}", text, taken ? "taken" : "FAIL ignored", screenName());
                return;
            }
        }
        LOG.error(TAG + "FAIL nothing called '{}' to click on {}", text, screenName());
    }

    /** Every widget must be on the screen, whole, and no two may cover each other. */
    private void inside() {
        Screen screen = minecraft.screen;
        List<AbstractWidget> all = widgets(screen).stream().filter(widget -> widget.visible).toList();
        int faults = 0;
        for (int i = 0; i < all.size(); i++) {
            AbstractWidget a = all.get(i);
            if (a.getX() < 0 || a.getY() < 0 || a.getRight() > screen.width || a.getBottom() > screen.height) {
                LOG.error(TAG + "FAIL '{}' leaves the screen: {},{} to {},{} of {}x{}", a.getMessage().getString(), a.getX(),
                        a.getY(), a.getRight(), a.getBottom(), screen.width, screen.height);
                faults++;
            }
            for (int j = i + 1; j < all.size(); j++) {
                AbstractWidget b = all.get(j);
                if (a.getX() < b.getRight() && b.getX() < a.getRight() && a.getY() < b.getBottom() && b.getY() < a.getBottom()) {
                    LOG.error(TAG + "FAIL '{}' covers '{}'", a.getMessage().getString(), b.getMessage().getString());
                    faults++;
                }
            }
        }
        LOG.info(TAG + "{} {} widgets on {} at {}x{} gui {}", faults == 0 ? "PASS" : "FAIL", all.size(), screenName(),
                minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), minecraft.getWindow().getGuiScale());
    }

    private String focused() {
        ComponentPath path = minecraft.screen == null ? null : minecraft.screen.getCurrentFocusPath();
        while (path instanceof ComponentPath.Path inner) {
            path = inner.childPath();
        }
        if (path == null) {
            return "nothing";
        }
        return path.component() instanceof AbstractWidget widget ? "'" + widget.getMessage().getString() + "'"
                : path.component().getClass().getSimpleName();
    }

    private void shot(String name) {
        Path file = FMLPaths.GAMEDIR.get().resolve("screenshots").resolve("start-" + name + ".png");
        try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
            LOG.info(TAG + "shot {}", name);
        } catch (IOException error) {
            LOG.error(TAG + "FAIL no picture {}", name, error);
        }
    }

    private String screenName() {
        return minecraft.screen == null ? "no screen" : minecraft.screen.getClass().getSimpleName();
    }

    private static List<AbstractWidget> widgets(ContainerEventHandler parent) {
        List<AbstractWidget> found = new ArrayList<>();
        if (parent != null) {
            for (GuiEventListener child : parent.children()) {
                if (child instanceof AbstractWidget widget) {
                    found.add(widget);
                }
            }
        }
        return found;
    }
}
