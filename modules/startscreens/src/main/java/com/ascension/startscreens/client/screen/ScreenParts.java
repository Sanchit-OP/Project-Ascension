package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.client.StartScreens;
import com.ascension.startscreens.internal.StartScreensConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** What {@link StartScreens} needs from this package. */
public final class ScreenParts {
    private ScreenParts() {
    }

    /** Hands a screen of ours the widgets other mods added to it. */
    public static void placeOthers(Screen screen, List<GuiEventListener> all) {
        if (screen instanceof Menu.TakesOthers page) {
            page.place(Menu.othersThan(page.own(), all));
        }
    }

    /** The player's switch, in the top left corner of Options. The screens change when Options closes. */
    public static Button onOff(OptionsScreen options) {
        int title = Minecraft.getInstance().font.width(options.getTitle());
        int room = options.width / 2 - title / 2 - 12;
        return Button.builder(words(), button -> {
            StartScreensConfig.setOurScreens(!StartScreensConfig.ourScreens());
            button.setMessage(words());
        }).bounds(4, 4, Math.min(room, 134), 16).build();
    }

    private static Component words() {
        return Component.translatable(StartScreensConfig.ourScreens() ? "ascension_startscreens.switch.ours"
                : "ascension_startscreens.switch.minecraft");
    }

    public static void release() {
        SmoothPicture.releaseAll();
    }
}
