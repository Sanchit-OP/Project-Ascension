package com.ascension.startscreens.client;

import com.ascension.startscreens.client.screen.FirstLightTitle;
import com.ascension.startscreens.client.screen.Letters;
import com.ascension.startscreens.client.screen.PausedScreen;
import com.ascension.startscreens.client.screen.ScreenParts;
import com.ascension.startscreens.client.screen.WorldsScreen;
import com.ascension.startscreens.client.sky.TheSky;
import com.ascension.startscreens.internal.StartScreensConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Puts our screens in the place of Minecraft's as they open, and Minecraft's back when the player says so or when one of
 * ours fails.
 *
 * <p>Only Minecraft's exact classes are replaced, after every other mod has had its say, so a mod with a title screen of
 * its own keeps it.
 */
public final class StartScreens {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");
    /** How far the other screens before a world look up from Earth, and how dark the sky behind their words is. */
    private static final double ELSEWHERE = 0.3;
    private static final int VEIL = 0x99020409;

    private static boolean failed;

    private StartScreens() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, StartScreens::opening);
        bus.addListener(EventPriority.LOWEST, StartScreens::made);
        bus.addListener(EventPriority.HIGHEST, StartScreens::background);
        bus.addListener((RenderGuiEvent.Pre event) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof PausedScreen && !minecraft.getDebugOverlay().showDebugScreen()) {
                event.setCanceled(true);              // hotbar and hearts would stand behind our words
            }
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> {
            TheSky.close();                           // nothing of the menus stays in graphics memory while playing
            ScreenParts.release();
            Letters.forget();
        });
    }

    public static boolean on() {
        return !failed && StartScreensConfig.ourScreens() && !Minecraft.getInstance().isDemo();
    }

    /** One of ours threw while drawing: Minecraft's screens for the rest of this session. */
    public static void fail(Throwable error) {
        if (!failed) {
            failed = true;
            LOG.error("One of our screens failed. Minecraft's own are used until the game is restarted.", error);
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.tell(() -> minecraft.setScreen(minecraft.screen));
        }
    }

    private static void opening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (on()) {
            try {
                if (next.getClass() == TitleScreen.class) {
                    event.setNewScreen(new FirstLightTitle());
                } else if (next.getClass() == SelectWorldScreen.class) {
                    event.setNewScreen(new WorldsScreen(event.getCurrentScreen() instanceof TitleScreen title ? title : null));
                } else if (next.getClass() == PauseScreen.class && ((PauseScreen) next).showsPauseMenu()) {
                    event.setNewScreen(new PausedScreen());
                }
            } catch (RuntimeException error) {
                fail(error);
            }
        } else if (next instanceof FirstLightTitle) {
            event.setNewScreen(new TitleScreen());
        } else if (next instanceof WorldsScreen worlds) {
            event.setNewScreen(new SelectWorldScreen(worlds.parent()));
        } else if (next instanceof PausedScreen) {
            event.setNewScreen(new PauseScreen(true));
        }
    }

    private static void made(ScreenEvent.Init.Post event) {
        ScreenParts.placeOthers(event.getScreen(), event.getListenersList());
        if (event.getScreen() instanceof OptionsScreen options) {
            event.addListener(ScreenParts.onOff(options));
        }
    }

    /** Options, servers, "loading world": before a world is open, Minecraft's other screens stand under the same sky. */
    private static void background(ScreenEvent.BackgroundRendered event) {
        if (Minecraft.getInstance().level != null || !on()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        try {
            TheSky.show(graphics, ELSEWHERE, null);
            graphics.fill(0, 0, event.getScreen().width, event.getScreen().height, VEIL);
        } catch (RuntimeException error) {
            fail(error);
        }
    }
}
