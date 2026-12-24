package com.ascension.startscreens.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One stop on the road up, as {@code assets/ascension_startscreens/worlds.json} lists them, lowest first. A new planet is
 * one line there and two pictures.
 *
 * @param ball its picture beside a name
 * @param view its large picture, or null
 * @param between true for the space between the worlds, which is no stop of its own
 */
record World(ResourceLocation dimension, Component name, ResourceLocation ball, ResourceLocation view, boolean between) {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");

    static List<World> road() {
        List<World> worlds = new ArrayList<>();
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(Ink.id("worlds.json"))) {
            for (JsonElement element : GsonHelper.getAsJsonArray(JsonParser.parseReader(in).getAsJsonObject(), "worlds")) {
                JsonObject line = element.getAsJsonObject();
                worlds.add(new World(ResourceLocation.parse(GsonHelper.getAsString(line, "dimension")),
                        Component.translatable(GsonHelper.getAsString(line, "name")),
                        ResourceLocation.parse(GsonHelper.getAsString(line, "ball")),
                        line.has("view") ? ResourceLocation.parse(GsonHelper.getAsString(line, "view")) : null,
                        GsonHelper.getAsBoolean(line, "between", false)));
            }
        } catch (Exception error) {
            LOG.error("worlds.json cannot be read, so no world has a picture", error);
        }
        return worlds;
    }

    static Optional<World> of(List<World> road, ResourceLocation dimension) {
        return road.stream().filter(world -> world.dimension.equals(dimension)).findFirst();
    }

    /** The dimension a saved world's player stands in, read on another thread; empty when there is no telling. */
    static CompletableFuture<Optional<ResourceLocation>> lastSeenIn(String levelId) {
        Path file = Minecraft.getInstance().getLevelSource().getLevelPath(levelId).resolve("level.dat");
        return CompletableFuture.supplyAsync(() -> {
            try {
                CompoundTag player = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("Data").getCompound("Player");
                return Optional.ofNullable(ResourceLocation.tryParse(player.getString("Dimension")))
                        .filter(found -> !found.getPath().isEmpty());
            } catch (Exception error) {
                LOG.debug("No player position in {}", file, error);
                return Optional.empty();
            }
        }, Util.ioPool());
    }
}
