package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.client.StartScreens;
import com.ascension.startscreens.client.loading.StudioLogo;
import com.ascension.startscreens.client.sky.Place;
import com.ascension.startscreens.client.sky.TheSky;
import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.internal.BrandingControl;

/**
 * Minecraft's title screen with the sun coming up behind it.
 *
 * <p>It is a {@link TitleScreen} and lets that make its buttons, then dresses the ones it knows and leaves any other
 * where {@link Menu.TakesOthers} puts it. The copyright line, the credits it opens and the disclaimer stay visible.
 */
public final class FirstLightTitle extends TitleScreen implements TheSky.Continues, Menu.TakesOthers {
    private static final String[] ROWS = {"menu.singleplayer", "menu.multiplayer", "menu.online", "fml.menu.mods", "menu.options",
        "menu.quit"};
    private static final Component DISCLAIMER = Component.translatable("ascension_startscreens.not_official");
    private static final float FIRST_ROW = 21;
    private static final float ROW = 17.5f;
    /** Between the name and the first row, at the least. */
    private static final float GAP = 11;
    /** One row of other mods' buttons with its heading. */
    private static final float OTHERS = 34;

    private final List<MenuEntry> entries = new ArrayList<>();
    private final List<GuiEventListener> own = new ArrayList<>();
    private List<AbstractWidget> others = List.of();
    private RealmsNotificationsScreen realmsNews;
    private MenuEntry realms;
    private Sheet sheet;
    private Component versions = Component.empty();
    private float foot;
    private float menuBottom;

    @Override
    protected void init() {
        super.init();
        sheet = Sheet.of(width, height);
        entries.clear();
        own.clear();
        realms = null;
        Map<String, AbstractWidget> originals = Menu.byKey(children());
        MenuEntry copyright = layFoot(originals);
        for (String key : ROWS) {
            if (!(originals.get(key) instanceof Button original)) {
                continue;                             // another mod took it away
            }
            removeWidget(original);
            MenuEntry entry = Menu.entry(original, entries.isEmpty() ? MenuEntry.Look.FIRST : MenuEntry.Look.ROW);
            entries.add(entry);
            own.add(addRenderableWidget(entry));
            if (key.equals("menu.online")) {
                realms = entry;
            }
        }
        layRows(0);
        layCorner(originals);
        if (copyright != null) {
            own.add(addRenderableWidget(copyright));
        }

        if (realmsNews == null) {
            realmsNews = new RealmsNotificationsScreen();
        }
        realmsNews.init(minecraft, width, height);
    }

    /** The menu between the name and the small print, as large as fits. */
    private void layRows(float forOthers) {
        float rows = FIRST_ROW + (entries.size() - 1) * ROW + forOthers;
        float room = foot - sheet.nameBottom() - 4;
        float size = Math.min(sheet.size(), room / (GAP + rows));
        float y = sheet.nameBottom() + Math.max(GAP * size, Math.min((room - size * rows) * 0.7f, 90 * sheet.unit()));
        for (MenuEntry entry : entries) {
            float row = (entry.first() ? FIRST_ROW : ROW) * size;
            entry.place(sheet.left(), y + row / 2, (entry.first() ? 11.5f : 9.5f) * size, row, 8 * size);
            y += row;
        }
        menuBottom = y;
    }

    /** The two lines at the bottom: what this is not, then versions on the left and Mojang's copyright on the right. */
    private MenuEntry layFoot(Map<String, AbstractWidget> originals) {
        StringJoiner lines = new StringJoiner("   ");
        BrandingControl.forEachLine(true, false, (index, line) -> lines.add(line));
        versions = Component.literal(lines.toString());
        float small = sheet.small();
        float room = sheet.right() - sheet.left();
        MenuEntry copyright = null;
        if (originals.get("title.credits") instanceof Button original) {
            removeWidget(original);
            copyright = Menu.entry(original, MenuEntry.Look.SMALL);
            float needed = copyright.widthAt(small) + Ink.width(versions, small, false) + 12;
            small *= Math.min(1, room / needed);
            copyright.place(sheet.right() - copyright.widthAt(small), height - 1.4f * small, small, small * 1.5f, 0);
        }
        footSize = small;
        foot = height - 3.8f * small;
        return copyright;
    }

    private float footSize;

    /** Language and accessibility: Minecraft's own icon buttons, above the copyright. */
    private void layCorner(Map<String, AbstractWidget> originals) {
        float x = sheet.right();
        for (String key : new String[] {"options.accessibility", "options.language"}) {
            AbstractWidget icon = originals.get(key);
            if (icon != null) {
                x -= icon.getWidth();
                icon.setX(Math.round(x));
                icon.setY(Math.round(foot - icon.getHeight() - 2));
                x -= 4;
                removeWidget(icon);
            }
        }
        for (String key : new String[] {"options.language", "options.accessibility"}) {
            if (originals.get(key) != null) {
                own.add(addRenderableWidget(originals.get(key)));
            }
        }
    }

    @Override
    public void place(List<AbstractWidget> others) {
        this.others = others;
        layRows(others.isEmpty() ? 0 : OTHERS);
        float top = menuBottom + sheet.small() * 1.7f;
        Menu.flow(others, sheet.left(), top, Math.max(sheet.left() + 210, width * 0.5f), foot - 1);
    }

    @Override
    public List<? extends GuiEventListener> own() {
        return own;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        try {
            draw(graphics, mouseX, mouseY, partialTick);
        } catch (RuntimeException error) {
            StartScreens.fail(error);
        }
    }

    private void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float risen = (float) TheSky.risen(System.nanoTime());
        Place centre = Place.centred(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
        TheSky.show(graphics, 0, centre.towards(sheet.name(), risen));
        StudioLogo.draw(graphics, false, 1);          // the end of its fade, if loading ended first

        float alpha = Ink.smooth(0.45f, 0.95f, risen);
        Menu.mark(entries);
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget) {
                widget.setAlpha(alpha);
            }
        }
        if (alpha < 0.02f) {
            return;                                   // they can be pressed already, as on Minecraft's own while it fades in
        }
        if (!Essential.draws(this, graphics, mouseX, mouseY, partialTick)) {
            for (Renderable part : renderables) {
                part.render(graphics, mouseX, mouseY, partialTick);
            }
        }
        Menu.heading(graphics, others, sheet, alpha);
        Ink.write(graphics, DISCLAIMER, sheet.left(), height - 2.9f * footSize, footSize, false, Ink.DIM, alpha * 0.85f, 0);
        Ink.write(graphics, versions, sheet.left(), height - 1.4f * footSize, footSize, false, Ink.DIM, alpha * 0.85f, 0);
        if (alpha > 0.95f) {
            drawRealmsNews(graphics, mouseX, mouseY, partialTick);
            ClientHooks.renderMainMenu(this, graphics, font, width, height, 0xFF000000);
        }
    }

    /** Minecraft draws these icons where its own Realms button ends; this moves that spot to the end of ours. */
    private void drawRealmsNews(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (realms == null) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(realms.end() + 50 - (width / 2f + 97), realms.middle() - (height / 4 + 90), 0);
        realmsNews.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    @Override
    public void tick() {
        realmsNews.tick();
    }

    @Override
    public void added() {
        super.added();
        if (realmsNews != null) {
            realmsNews.added();
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (realmsNews != null) {
            realmsNews.removed();
        }
    }
}
