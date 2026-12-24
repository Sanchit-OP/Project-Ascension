package com.ascension.startscreens.client.loading;

import com.ascension.startscreens.client.sky.Frame;
import com.ascension.startscreens.client.sky.TheSky;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The second part of loading: the first window's picture, going on without a seam.
 *
 * <p>Does what Minecraft's overlay does and in the same order (report the result once, prepare the screen underneath,
 * leave), and only draws differently. If drawing fails, Minecraft's own takes over from inside: this extends it.
 */
public final class FirstLightOverlay extends LoadingOverlay {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");
    private static final double FADE_SECONDS = 0.7;

    private final Minecraft minecraft;
    private final ReloadInstance reload;
    private final Consumer<Optional<Throwable>> done;
    private final DoubleSupplier firstPart;
    private final Runnable started;
    private final Runnable finished;
    private final StudioLogo logo = new StudioLogo();
    private double from = -1;
    private double shown;
    private long lastFrame;
    private long reportedAt;
    private boolean broken;

    FirstLightOverlay(Minecraft minecraft, ReloadInstance reload, Consumer<Optional<Throwable>> done, long opened,
            DoubleSupplier firstPart, Runnable started, Runnable finished) {
        super(minecraft, reload, done, false);
        this.minecraft = minecraft;
        this.reload = reload;
        this.done = done;
        this.firstPart = firstPart;
        this.started = started;
        this.finished = finished;
        TheSky.openedAt(opened);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (broken) {
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        long now = System.nanoTime();
        if (from < 0) {
            started.run();
            from = firstPart.getAsDouble();
            shown = from;
            lastFrame = now;
        }
        double passed = (now - lastFrame) / 1e9;
        advance(passed);
        lastFrame = now;
        try {
            draw(graphics, partialTick, now, passed);
        } catch (Throwable error) {
            LOG.error("Our loading screen failed while drawing. Minecraft's own takes over.", error);
            broken = true;
            if (reportedAt != 0) {
                minecraft.setOverlay(null);           // the result is already reported; Minecraft's would report it twice
            }
            return;
        }
        if (reportedAt == 0 && reload.isDone()) {
            reportedAt = now;
            finished.run();
            report();
            if (minecraft.screen != null) {
                minecraft.screen.init(minecraft, graphics.guiWidth(), graphics.guiHeight());
            }
        }
    }

    private void advance(double seconds) {
        double target = reload.isDone() ? 1 : from + (1 - from) * reload.getActualProgress();
        double haste = reload.isDone() ? 7 : 3;
        shown += Math.max(0, target - shown) * (1 - Math.exp(-seconds * haste));
        if (reload.isDone() && shown > 0.999) {
            shown = 1;
        }
    }

    private void draw(GuiGraphics graphics, float partialTick, long now, double passed) {
        double alpha = 1;
        if (reportedAt != 0) {
            if (minecraft.screen instanceof TheSky.Continues) {
                if (shown == 1) {                     // the title draws this same picture from here on
                    TheSky.sunIsUpNext(now);
                    minecraft.setOverlay(null);
                }
            } else {                                  // any other screen: uncover it
                alpha = 1 - (now - reportedAt) / 1e9 / FADE_SECONDS;
                if (alpha <= 0) {
                    minecraft.setOverlay(null);
                    alpha = 0;
                }
                if (minecraft.screen != null) {
                    minecraft.screen.render(graphics, 0, 0, partialTick);
                }
            }
        }
        if (alpha > 0) {
            TheSky.draw(graphics, Frame.loading(shown, TheSky.seconds(now)), alpha);
            logo.draw(graphics, passed, shown, alpha);
        }
    }

    private void report() {
        try {
            reload.checkExceptions();
            done.accept(Optional.empty());
        } catch (Throwable error) {
            done.accept(Optional.of(error));
        }
    }
}
