package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.client.StartScreens;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Minecraft's pause menu beside the road up, with the world you are in marked on it. The game stays in view. */
public final class PausedScreen extends PauseScreen implements Menu.TakesOthers {
    private static final String[] ROWS = {"menu.returnToGame", "gui.advancements", "gui.stats", "menu.options", "fml.menu.mods",
        "menu.shareToLan", "menu.playerReporting", "menu.returnToMenu", "menu.disconnect", "multiplayer.disconnect"};
    /** Links to web pages: small print at the bottom. */
    private static final String[] LINKS = {"menu.sendFeedback", "menu.reportBugs", "menu.feedback", "menu.server_links"};
    private static final Component YOU_ARE_HERE = Component.translatable("ascension_startscreens.you_are_here");
    private static final ResourceLocation DRAFT = ResourceLocation.withDefaultNamespace("icon/draft_report");
    private static final float FIRST_ROW = 21;
    private static final float ROW = 17.5f;
    private static final float LEAVE_GAP = 6;

    private final List<World> road = World.road();
    private final List<MenuEntry> entries = new ArrayList<>();
    private final List<GuiEventListener> own = new ArrayList<>();
    private List<AbstractWidget> others = List.of();
    private Sheet sheet;
    private MenuEntry leave;
    private float headingY;
    private float headingSize;
    private float bottom;
    private float foot;

    public PausedScreen() {
        super(true);
    }

    @Override
    protected void init() {
        super.init();
        sheet = Sheet.of(width, height);
        entries.clear();
        own.clear();
        for (GuiEventListener child : List.copyOf(children())) {
            if (child instanceof StringWidget) {
                removeWidget(child);                  // "Game Menu" in the middle: our heading says it
            }
        }
        Map<String, AbstractWidget> originals = Menu.byKey(children());
        List<String> rows = new ArrayList<>(List.of(ROWS));
        rows.removeIf(key -> !(originals.get(key) instanceof Button));
        layLinks(originals);

        float top = 214 * sheet.unit();
        float needed = 25 + FIRST_ROW + (rows.size() - 1) * ROW + LEAVE_GAP + 30;
        float size = Math.min(sheet.size(), (foot - 8) / needed);
        headingSize = 17 * size;
        headingY = Math.max(headingSize * 0.75f + 4, 150 * sheet.unit());
        headingY = Math.min(headingY, Math.max(headingSize * 0.75f + 4, foot - size * needed));
        top = headingY + 25 * size;
        float y = top;
        for (String key : rows) {
            Button original = (Button) originals.get(key);
            removeWidget(original);
            boolean first = entries.isEmpty();
            boolean last = key.equals(rows.getLast());
            MenuEntry entry = new MenuEntry(original, first ? MenuEntry.Look.FIRST : MenuEntry.Look.ROW);
            float row = (first ? FIRST_ROW : ROW) * size;
            y += last ? LEAVE_GAP * size : 0;
            entry.place(sheet.left(), y + row / 2, (first ? 11.5f : 9.5f) * size, row, 8 * size);
            y += row;
            entries.add(entry);
            own.add(addRenderableWidget(entry));
            leave = entry;
        }
        bottom = y;
        for (MenuEntry link : links) {
            own.add(addRenderableWidget(link));
        }
    }

    private final List<MenuEntry> links = new ArrayList<>();

    private void layLinks(Map<String, AbstractWidget> originals) {
        links.clear();
        float size = sheet.small();
        float x = sheet.left();
        foot = height - 3 * size;
        for (String key : LINKS) {
            if (originals.get(key) instanceof Button original) {
                removeWidget(original);
                MenuEntry link = new MenuEntry(original, MenuEntry.Look.SMALL).place(x, height - 1.8f * size, size, size * 1.7f, 0);
                x += link.getWidth() + size * 1.4f;
                links.add(link);
            }
        }
    }

    @Override
    public void place(List<AbstractWidget> others) {
        this.others = others;
        Menu.flow(others, sheet.left(), bottom + sheet.small() * 1.7f, Math.max(sheet.left() + 210, width * 0.5f), foot - 1);
    }

    @Override
    public List<? extends GuiEventListener> own() {
        return own;
    }

    // --- drawing -----------------------------------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float unit = sheet.unit();
        Ink.bar(graphics, 0, 0, width, height, 0x040810, 0.16f);
        Ink.shade(graphics, 0, 0, Math.max(200, 1100 * unit), height, 0x040810, 0.84f, 0);
        float words = width - Math.max(95, 440 * unit);
        float middle = words - Math.max(45, 210 * unit);
        Ink.shade(graphics, middle - Math.max(110, 520 * unit), 0, middle, height, 0x040810, 0, 0.3f);
        Ink.shade(graphics, middle, 0, words, height, 0x040810, 0.3f, 0.62f);
        Ink.shade(graphics, words, 0, width, height, 0x040810, 0.62f, 0.76f);
        NeoForge.EVENT_BUS.post(new ScreenEvent.BackgroundRendered(this, graphics));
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
        Menu.mark(entries);
        if (Essential.HERE) {
            super.render(graphics, mouseX, mouseY, partialTick);        // the same two steps, and Essential hears of them
        } else {
            renderBackground(graphics, mouseX, mouseY, partialTick);
            for (Renderable part : renderables) {
                part.render(graphics, mouseX, mouseY, partialTick);
            }
        }
        Component heading = Component.translatable(isPauseScreen() && minecraft.isPaused() ? "menu.paused" : "menu.game");
        Ink.write(graphics, heading, sheet.left(), headingY, headingSize, true, Ink.PALE, 1, 0);
        Ink.write(graphics, Component.literal(where()), sheet.left(), headingY + headingSize * 0.85f, headingSize * 0.42f, false, Ink.DIM, 1, 0);
        Menu.heading(graphics, others, sheet, 1);
        if (leave != null && minecraft.getReportingContext().hasDraftReport()) {
            RenderSystem.enableBlend();
            graphics.blitSprite(DRAFT, Math.round(leave.end()), Math.round(leave.middle() - 7), 15, 15);
        }
        drawRoad(graphics);
    }

    /** The name of the world or the server. */
    private String where() {
        if (minecraft.getSingleplayerServer() != null) {
            return minecraft.getSingleplayerServer().getWorldData().getLevelName();
        }
        return minecraft.getCurrentServer() == null ? "" : minecraft.getCurrentServer().name;
    }

    private void drawRoad(GuiGraphics graphics) {
        List<World> stops = road.stream().filter(world -> !world.between()).toList();
        if (stops.isEmpty() || minecraft.level == null) {
            return;
        }
        ResourceLocation here = minecraft.level.dimension().location();
        float size = Math.min(sheet.size(), height / 240f);
        float x = width - Math.max(20 * size, 230 * sheet.unit());
        float low = height * 0.815f;
        float high = height * 0.2f;
        float step = stops.size() < 2 ? 0 : (low - high) / (stops.size() - 1);
        float half = Math.max(sheet.pixel(), 0.6f * size) / 2;
        Ink.bar(graphics, x - half, high, x + half, low, 0xD6E0F0, 0.45f);
        for (int i = 0; i < stops.size(); i++) {
            World stop = stops.get(i);
            stop(graphics, stop.name(), stop.ball(), x, low - i * step, size, stop.dimension().equals(here));
        }
        World.of(road, here).filter(World::between).ifPresent(space ->
                stop(graphics, space.name(), space.ball(), x, low - step / 2, size, true));
    }

    private void stop(GuiGraphics graphics, Component name, ResourceLocation ball, float x, float y, float size, boolean here) {
        float wide = (here ? 29 : 20) * size;
        if (here) {
            float ring = 38 * size;
            Ink.picture(graphics, Ink.id("textures/gui/ring.png"), x - ring / 2, y - ring / 2, ring, ring, 1);
        }
        Ink.picture(graphics, ball, x - wide / 2, y - wide / 2, wide, wide, 1);
        float end = x - 23 * size;
        Ink.write(graphics, name, end, y - (here ? 3.6f * size : 0), (here ? 8.5f : 7) * size, here, here ? Ink.WHITE : Ink.PLAIN, 1, 1);
        if (here) {
            Ink.write(graphics, YOU_ARE_HERE, end, y + 5.4f * size, 6.5f * size, false, Ink.GOLD, 1, 1);
        }
    }
}
