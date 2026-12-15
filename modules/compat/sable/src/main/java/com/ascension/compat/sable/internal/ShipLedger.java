package com.ascension.compat.sable.internal;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A saved copy of every ship that crosses, kept on disk so a crossing that goes wrong can be undone.
 *
 * <p><strong>Why.</strong> A ship is the work of hours and a crossing takes it out of one level and
 * puts it into another through Sable's internal save and load. Before the ship leaves, the same data
 * Sable would write for it (every part, as {@code SubLevelSerializer.toData} makes it) and the
 * entities inside it are written to {@code <world>/ascension/ship-ledger/<ship id>.nbt}, so an
 * operator can list the copies ({@code /ascension sable ledger}) and put a ship back where it left
 * ({@code /ascension sable restore <ship id>}).
 *
 * <p><strong>Kept small.</strong> One file per ship, overwritten by its next crossing, and only the
 * {@link #KEEP} newest files stay. Written on the IO pool, never on the tick. Nothing is held in
 * memory: the files are the registry.
 */
public final class ShipLedger {

    private static final Logger LOGGER = LoggerFactory.getLogger(ShipLedger.class);

    /** How many ships' copies stay on disk. */
    static final int KEEP = 20;

    private ShipLedger() {
    }

    /**
     * Writes {@code ship}'s copy. {@code saved} are its parts as they were before the move (the ship
     * first) and {@code cargo} the entities taken out of it. The tags are only read here, and are not
     * changed by the move afterwards, so the write can happen on another thread.
     */
    static void keep(MinecraftServer server, UUID ship, ResourceKey<Level> from, ResourceKey<Level> to,
            List<SubLevelData> saved, List<CompoundTag> cargo) {
        CompoundTag file = new CompoundTag();
        file.putUUID("ship", ship);
        file.putString("from", from.location().toString());
        file.putString("to", to.location().toString());
        file.putLong("time", System.currentTimeMillis());
        ListTag parts = new ListTag();
        saved.forEach(part -> parts.add(part.fullTag()));
        file.put("parts", parts);
        ListTag entities = new ListTag();
        entities.addAll(cargo);
        file.put("entities", entities);
        Path directory = directory(server);
        Util.ioPool().execute(() -> {
            try {
                Files.createDirectories(directory);
                NbtIo.writeCompressed(file, directory.resolve(ship + ".nbt"));
                prune(directory);
            } catch (IOException e) {
                LOGGER.warn("Could not keep a copy of ship {}: {}", ship, e.toString());
            }
        });
    }

    /** One line a ship: its id, size and age, newest first. */
    static List<String> list(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory(server))) {
            files.filter(file -> file.getFileName().toString().endsWith(".nbt"))
                    .sorted(Comparator.comparingLong(ShipLedger::modified).reversed())
                    .forEach(file -> {
                        String name = file.getFileName().toString();
                        long minutes = (System.currentTimeMillis() - modified(file)) / 60_000L;
                        lines.add(name.substring(0, name.length() - 4) + "  " + (size(file) / 1024) + " KB  " + minutes + " min ago");
                    });
        } catch (IOException e) {
            // no directory yet: nothing has crossed
        }
        return lines;
    }

    /**
     * Puts a kept ship back into the level it left, where it left, with the entities it held.
     * Returns null on success, or why not. Refused if its storage slot is in use in any level (the
     * ship, or a parked ship, is still there) so a ship is never put in twice.
     */
    @Nullable
    static Component restore(MinecraftServer server, UUID ship) {
        Path path = directory(server).resolve(ship + ".nbt");
        CompoundTag file;
        try {
            file = NbtIo.readCompressed(path, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            return Component.literal("No kept copy of ship " + ship + ".");
        }
        ResourceLocation id = ResourceLocation.tryParse(file.getString("from"));
        ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        ServerSubLevelContainer ships = level == null ? null : SubLevelContainer.getContainer(level);
        if (ships == null) {
            return Component.literal("The level " + file.getString("from") + " is not loaded.");
        }
        List<SubLevelData> parts = new ArrayList<>();
        for (Tag tag : file.getList("parts", Tag.TAG_COMPOUND)) {
            parts.add(SubLevelSerializer.fromData((CompoundTag) tag));
        }
        for (SubLevelData part : parts) {
            CompoundTag plot = part.fullTag().getCompound("plot");
            for (ServerLevel other : server.getAllLevels()) {
                ServerSubLevelContainer there = SubLevelContainer.getContainer(other);
                if (there != null && there.getOccupancy().get(there.getIndex(plot.getInt("plot_x"), plot.getInt("plot_z")))) {
                    return Component.literal("The ship's storage slot is in use in " + other.dimension().location()
                            + ": the ship, or a parked one, is still there. Not restored.");
                }
            }
        }
        List<ServerSubLevel> loaded = new ArrayList<>();
        for (SubLevelData part : parts) {
            ServerSubLevel back = SubLevelSerializer.fullyLoad(level, part);
            if (back == null) {
                loaded.forEach(each -> ships.removeSubLevel(each, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
                return Component.literal("Sable could not load the ship in " + file.getString("from") + "; see the log.");
            }
            loaded.add(back);
        }
        List<CompoundTag> cargo = new ArrayList<>();
        for (Tag tag : file.getList("entities", Tag.TAG_COMPOUND)) {
            cargo.add((CompoundTag) tag);
        }
        ShipTransfer.addEntities(level, cargo);
        return null;
    }

    private static Path directory(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("ascension").resolve("ship-ledger");
    }

    private static void prune(Path directory) throws IOException {
        List<Path> files;
        try (Stream<Path> stream = Files.list(directory)) {
            files = stream.filter(file -> file.getFileName().toString().endsWith(".nbt"))
                    .sorted(Comparator.comparingLong(ShipLedger::modified).reversed()).toList();
        }
        for (int i = KEEP; i < files.size(); i++) {
            Files.deleteIfExists(files.get(i));
        }
    }

    private static long modified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0L;
        }
    }
}
