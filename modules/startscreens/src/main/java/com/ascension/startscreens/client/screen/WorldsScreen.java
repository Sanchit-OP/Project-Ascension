package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.client.StartScreens;
import com.ascension.startscreens.client.sky.TheSky;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelSummary;

/** Minecraft's world list, with the world each save was left in hanging in the sky beside it. */
public final class WorldsScreen extends SelectWorldScreen implements Menu.TakesOthers {
    private static final Component HEADING = Component.translatable("ascension_startscreens.your_worlds");
    private static final Component SEARCH = Component.translatable("ascension_startscreens.search");
    private static final String[] ACTIONS = {"selectWorld.create", "selectWorld.edit", "selectWorld.delete", "selectWorld.recreate"};
    private static final double TURN_SECONDS = 0.5;

    private final List<World> road = World.road();
    private final Map<String, CompletableFuture<Optional<ResourceLocation>>> places = new HashMap<>();
    private final Map<WorldListEntry, LevelSummary> summaries = new IdentityHashMap<>();
    private final List<GuiEventListener> own = new ArrayList<>();
    private List<AbstractWidget> others = List.of();
    private Sheet sheet;
    private WorldsList worlds;
    private boolean asking;
    private LevelSummary answer;
    private ResourceLocation view;
    private ResourceLocation viewBefore;
    private long viewSince;
    private float foot;
    private float headingSize;
    private float headingY;

    public WorldsScreen(Screen parent) {
        super(parent);
    }

    /** Where Back leads. */
    public Screen parent() {
        return lastScreen;
    }

    @Override
    protected void init() {
        super.init();                                 // makes its list and buttons; ours stand in front of them
        own.clear();
        summaries.clear();
        sheet = Sheet.of(width, height);
        float size = Math.min(sheet.size(), height / 240f);
        Map<String, AbstractWidget> originals = Menu.byKey(children());
        WorldSelectionList before = worlds;
        for (GuiEventListener child : List.copyOf(children())) {
            if (child instanceof WorldSelectionList list) {
                before = before == null ? list : before;
                removeWidget(list);
            }
        }
        int left = Math.round(Math.max(8, 96 * sheet.unit()));
        int listWidth = Math.min(width - left - 8, Math.round(Math.max(210 * size, 804 * sheet.unit() + 10)));
        headingSize = 15 * size;
        headingY = Math.max(14 * size, 116 * sheet.unit());
        int top = Math.round(headingY + 14 * size);
        float foot = Math.min(height - 14 * size, height - 134 * sheet.unit());
        int bottom = Math.round(foot - 16 * size);
        this.foot = foot;
        int row = Math.round(38 * size);
        worlds = new WorldsList(this, minecraft, sheet, left, top, listWidth, bottom - top, row, searchBox.getValue(), before);

        int searchWidth = Math.round(Math.min(110 * size, listWidth - Ink.width(HEADING, headingSize, true) - 24));
        searchBox.setX(left + listWidth - 10 - searchWidth);
        searchBox.setY(Math.round(headingY - 6));
        searchBox.setWidth(searchWidth);
        searchBox.setHeight(12);
        searchBox.setBordered(false);
        searchBox.setHint(Letters.forMinecraft(SEARCH));
        searchBox.setResponder(worlds::updateFilter);
        own.add(searchBox);
        own.add(addRenderableWidget(worlds));

        layActions(originals, left, foot, size);
        updateButtonStatus(worlds.getSelected() instanceof WorldListEntry entry ? summaryOf(entry) : null);
    }

    private void layActions(Map<String, AbstractWidget> originals, int left, float y, float size) {
        List<MenuEntry> row = new ArrayList<>();
        AbstractWidget play = originals.get("selectWorld.select");
        if (play instanceof Button original) {
            removeWidget(original);
            row.add(new MenuEntry(Button.builder(original.getMessage(), pressed -> chosen().ifPresent(WorldListEntry::joinWorld)).build(),
                    MenuEntry.Look.GOLD).follow(original));
        }
        for (String key : ACTIONS) {
            if (originals.get(key) instanceof Button original) {
                removeWidget(original);
                Button pressed = switch (key) {       // the originals ask the list we took away
                    case "selectWorld.edit" -> ours(original, WorldListEntry::editWorld);
                    case "selectWorld.delete" -> ours(original, WorldListEntry::deleteWorld);
                    case "selectWorld.recreate" -> ours(original, WorldListEntry::recreateWorld);
                    default -> original;
                };
                row.add(new MenuEntry(pressed, MenuEntry.Look.SMALL).follow(original));
            }
        }
        MenuEntry back = originals.get("gui.back") instanceof Button original ? new MenuEntry(original, MenuEntry.Look.SMALL) : null;
        if (back != null) {
            removeWidget(originals.get("gui.back"));
        }

        float text = 8 * size;
        float gap = 14 * size;
        float goldPadding = 34 * size;
        float needed = goldPadding + gap * (row.size() + 1);
        for (MenuEntry entry : row) {
            needed += entry.widthAt(text);
        }
        needed += back == null ? 0 : back.widthAt(text);
        float fit = Math.min(1, (sheet.right() - left) / needed);
        float x = left;
        for (MenuEntry entry : row) {
            boolean gold = entry == row.getFirst() && play != null;
            entry.place(x, y, text * fit, (gold ? 19 : 14) * size, gold ? goldPadding * fit : 0);
            x += entry.getWidth() + gap * fit;
            own.add(addRenderableWidget(entry));
        }
        if (back != null) {
            back.place(sheet.right() - back.widthAt(text * fit), y, text * fit, 14 * size, 0);
            own.add(addRenderableWidget(back));
        }
    }

    private Button ours(Button original, java.util.function.Consumer<WorldListEntry> action) {
        return Button.builder(original.getMessage(), pressed -> chosen().ifPresent(action)).build();
    }

    private Optional<WorldListEntry> chosen() {
        return worlds.getSelectedOpt();
    }

    @Override
    public void place(List<AbstractWidget> others) {
        this.others = others;
        if (!others.isEmpty()) {                      // beside the list, at the top right
            float left = worlds.getRight() + 8;
            Menu.flow(others, left, headingY - 4, Math.max(left + 60, sheet.right()), height * 0.5f);
        }
    }

    @Override
    public List<? extends GuiEventListener> own() {
        return own;
    }

    // --- what a row is about -----------------------------------------------------------------------------------------

    /** Minecraft keeps a row's summary to itself, but tells this screen when the row is chosen; so choose it for a moment. */
    LevelSummary summaryOf(WorldListEntry entry) {
        return summaries.computeIfAbsent(entry, row -> {
            WorldSelectionList.Entry before = worlds.getSelected();
            asking = true;
            worlds.setSelected(row);
            LevelSummary found = answer;
            worlds.setSelected(before);
            asking = false;
            return found;
        });
    }

    @Override
    public void updateButtonStatus(LevelSummary summary) {
        if (asking) {
            answer = summary;
        } else {
            super.updateButtonStatus(summary);
        }
    }

    /** The world this save was left in, or null while it is being read or when we have no picture of it. */
    World stopOf(LevelSummary summary) {
        if (summary instanceof LevelSummary.SymlinkLevelSummary || summary instanceof LevelSummary.CorruptedLevelSummary) {
            return null;                              // Minecraft does not trust these files, so neither do we
        }
        return places.computeIfAbsent(summary.getLevelId(), World::lastSeenIn).getNow(Optional.empty())
                .flatMap(dimension -> World.of(road, dimension)).orElse(null);
    }

    // --- drawing -----------------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        try {
            draw(graphics, mouseX, mouseY, partialTick);
        } catch (RuntimeException error) {
            StartScreens.fail(error);
        }
    }

    private void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        TheSky.show(graphics, 1, null);
        drawView(graphics);
        float edge = worlds.getRight() + 30;
        Ink.bar(graphics, 0, 0, worlds.getRight() * 0.75f, height, Ink.NIGHT, 0.55f);
        Ink.shade(graphics, worlds.getRight() * 0.75f, 0, edge, height, Ink.NIGHT, 0.55f, 0);
        float dark = foot - 10 * Math.min(sheet.size(), height / 240f);       // the actions must be read on a white Moon too
        Ink.fall(graphics, 0, dark - 150 * sheet.unit(), width, dark, Ink.NIGHT, 0, 0.82f);
        Ink.bar(graphics, 0, dark, width, height, Ink.NIGHT, 0.82f);
        for (Renderable part : renderables) {
            part.render(graphics, mouseX, mouseY, partialTick);
        }
        Ink.write(graphics, HEADING, worlds.getX() + 4, headingY, headingSize, true, Ink.PALE, 1, 0);
        float under = searchBox.getY() + searchBox.getHeight();
        Ink.bar(graphics, searchBox.getX() - 2, under, searchBox.getRight(), under + Math.max(sheet.pixel(), 0.4f),
                searchBox.isFocused() ? Ink.GOLD : Ink.DIM, searchBox.isFocused() ? 0.9f : 0.45f);
        searchBox.render(graphics, mouseX, mouseY, partialTick);
        Menu.heading(graphics, others, sheet, 1);
    }

    /** The chosen save's world, large, turning over to the next one when the choice changes. */
    private void drawView(GuiGraphics graphics) {
        if (chosen().isEmpty() && !worlds.children().isEmpty()) {
            Ink.picture(graphics, view, viewX(), viewY(), 1200 * sheet.unit(), 1200 * sheet.unit(), view == null ? 0 : 1);
            return;                                   // the list was only just made; its first row is chosen in a moment
        }
        World stop = chosen().map(this::summaryOf).map(this::stopOf).orElse(null);
        ResourceLocation wanted = stop == null ? null : stop.view();
        long now = System.nanoTime();
        if (!java.util.Objects.equals(wanted, view)) {
            viewBefore = view;
            view = wanted;
            viewSince = now;
        }
        float turned = Ink.smooth(0, 1, (float) ((now - viewSince) / 1e9 / TURN_SECONDS));
        float unit = sheet.unit();
        float size = 1200 * unit;
        float x = viewX();
        float y = viewY();
        if (viewBefore != null && turned < 1) {
            Ink.picture(graphics, viewBefore, x, y - 40 * unit * turned, size, size, 1 - turned);
        }
        if (view != null) {
            Ink.picture(graphics, view, x, y + 40 * unit * (1 - turned), size, size, turned);
        }
    }

    private float viewX() {
        float size = 1200 * sheet.unit();
        return Math.max(width / 2f + 540 * sheet.unit(), worlds.getRight() + size * 0.42f) - size / 2;
    }

    private float viewY() {
        return height - 520 * sheet.unit() - 600 * sheet.unit();
    }

    @Override
    public void removed() {
        super.removed();
        if (worlds != null) {
            worlds.children().forEach(WorldSelectionList.Entry::close);
        }
    }
}
