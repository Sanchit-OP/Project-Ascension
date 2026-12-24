package com.ascension.compat.sable.internal;

import com.ascension.core.api.journal.Journal;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.network.udp.SableUDPServer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * What only Sable knows, for the server's journal (ADR-0045): how many ships a world holds and how big they are, and whether a
 * player gets their positions the quick way (UDP) or has fallen back to the game's own connection, where one lost packet holds up
 * all that follow it.
 */
public final class ShipFacts {

    private static final int LARGEST = 5;

    private ShipFacts() {
    }

    public static void register() {
        Journal.describeWorld(ShipFacts::ships);
        Journal.describePlayer(ShipFacts::way);
    }

    private static void ships(ServerLevel level, BiConsumer<String, Object> tell) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships == null || ships.getAllSubLevels().isEmpty()) {
            return;
        }
        List<List<Integer>> sizes = new ArrayList<>();
        for (ServerSubLevel each : ships.getAllSubLevels()) {
            BoundingBox3ic box = each.getPlot().getBoundingBox();
            // A ship that is just being taken apart has none.
            sizes.add(box == null ? List.of(0, 0, 0) : List.of(box.maxX() - box.minX() + 1, box.maxY() - box.minY() + 1, box.maxZ() - box.minZ() + 1));
        }
        tell.accept("ships", sizes.size());
        sizes.sort(Comparator.comparingInt((List<Integer> size) -> size.get(0) * size.get(1) * size.get(2)).reversed());
        tell.accept("largest", sizes.stream().limit(LARGEST).map(size -> size.get(0) + "x" + size.get(1) + "x" + size.get(2)).toList());
    }

    private static void way(ServerPlayer player, BiConsumer<String, Object> tell) {
        SableUDPServer udp = SableUDPServer.getServer(player.server);
        tell.accept("ships_by", udp != null && udp.isConnectedTo(player) ? "udp" : "tcp");
    }
}
