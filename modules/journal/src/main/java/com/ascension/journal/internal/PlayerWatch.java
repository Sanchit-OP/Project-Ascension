package com.ascension.journal.internal;

import com.ascension.core.api.journal.Journal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerNegotiationEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Each player's line: how long they took to get in, how their connection holds up, which world they are in and for how long, and
 * why they left. Known by uuid while they are on, written by name.
 */
final class PlayerWatch {

    /** Chunks have stopped coming in for this long: everything around the player is there. */
    private static final double SETTLED = 2.0;
    private static final double GIVE_UP = 120.0;
    private static final int MOST_KNOCKING = 64;

    /** Getting into a world, from the moment the player is put there until the last chunk of their view was sent. */
    private static final class Arrival {
        final double began;
        double ground = -1;
        double last = -1;
        int chunks;

        Arrival(double began) {
            this.began = began;
        }
    }

    private static final class Known {
        final String name;
        final double joined;
        final PingMeter ping = new PingMeter();
        final Map<String, Double> worlds = new LinkedHashMap<>();
        String world;
        double worldSince;
        @Nullable
        Arrival arrival;

        Known(String name, String world, double now) {
            this.name = name;
            this.joined = now;
            this.world = world;
            this.worldSince = now;
            this.arrival = new Arrival(now);
        }

        double leaveWorld(double now) {
            double stayed = now - worldSince;
            worlds.merge(world, stayed, Double::sum);
            worldSince = now;
            return stayed;
        }
    }

    private final Keeper keeper;
    private final Map<UUID, Known> known = new HashMap<>();
    /** When somebody began to connect, by name; written by the network's threads. */
    private final Map<String, Double> knocking = new ConcurrentHashMap<>();

    PlayerWatch(Keeper keeper) {
        this.keeper = keeper;
    }

    void register(IEventBus bus) {
        bus.addListener(this::onKnock);
        bus.addListener(EventPriority.LOWEST, this::onJoined);
        bus.addListener(EventPriority.HIGHEST, this::onLeft);
        bus.addListener(EventPriority.LOWEST, this::onChangedWorld);
        bus.addListener(this::onChunkSent);
        bus.addListener(this::onAdvancement);
    }

    void clear() {
        known.clear();
        knocking.clear();
    }

    private void onKnock(PlayerNegotiationEvent event) {
        if (!keeper.isOpen()) {
            return;
        }
        if (knocking.size() >= MOST_KNOCKING) { // strangers on an open port, who never come in: the one who knocked first is forgotten
            knocking.entrySet().stream().min(Map.Entry.comparingByValue()).ifPresent(oldest -> knocking.remove(oldest.getKey(), oldest.getValue()));
        }
        knocking.put(event.getProfile().getName(), keeper.now());
    }

    private void onJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!keeper.isOpen() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        keeper.somebodyJoined(player.server);
        double now = keeper.now();
        String world = player.level().dimension().location().toString();
        known.put(player.getUUID(), new Known(player.getScoreboardName(), world, now));
        Double knocked = knocking.remove(player.getGameProfile().getName());
        Map<String, Object> map = place(player);
        if (knocked != null) {
            map.put("login_s", Round.one(now - knocked));
        }
        map.put("online", player.server.getPlayerCount());
        keeper.tell("join", false, 0, () -> map);
    }

    private void onLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!keeper.isOpen() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Known who = known.remove(player.getUUID());
        Map<String, Object> map = place(player);
        map.put("why", why(player));
        if (who != null) {
            double now = keeper.now();
            who.leaveWorld(now);
            map.put("s", Math.round(now - who.joined));
            Map<String, Object> worlds = new LinkedHashMap<>();
            who.worlds.forEach((world, seconds) -> worlds.put(world, Math.round(seconds)));
            map.put("worlds", worlds);
            map.put("ping", who.ping.take());
        }
        keeper.tell("leave", true, 0, () -> map);
        keeper.somebodyLeft(player.server);
    }

    private static String why(ServerPlayer player) {
        Connection connection = player.connection == null ? null : player.connection.getConnection();
        DisconnectionDetails details = connection == null ? null : connection.getDisconnectionDetails();
        return details == null ? "unknown" : Scrub.text(details.reason().getString());
    }

    private void onChangedWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && known.get(player.getUUID()) instanceof Known who) {
            double now = keeper.now();
            Map<String, Object> map = place(player);
            map.put("from", who.world);
            map.put("stayed_s", Math.round(who.leaveWorld(now)));
            who.world = event.getTo().location().toString();
            who.arrival = new Arrival(now);
            keeper.tell("world", false, 0, () -> map);
        }
    }

    private void onChunkSent(ChunkWatchEvent.Sent event) {
        Known who = known.get(event.getPlayer().getUUID());
        if (who != null && who.arrival != null) {
            Arrival arrival = who.arrival;
            arrival.chunks++;
            arrival.last = keeper.now();
            ChunkPos under = event.getPlayer().chunkPosition();
            if (arrival.ground < 0 && event.getPos().equals(under)) {
                arrival.ground = arrival.last;
            }
        }
    }

    private void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (keeper.isOpen() && event.getEntity() instanceof ServerPlayer player && event.getAdvancement().value().display().isPresent()) {
            String who = player.getScoreboardName();
            String id = event.getAdvancement().id().toString();
            String title = event.getAdvancement().value().display().get().getTitle().getString();
            keeper.tell("advancement", false, 0, () -> new LinkedHashMap<>(Map.of("who", who, "id", id, "title", title)));
        }
    }

    /** Once a second. */
    void look(MinecraftServer server) {
        double now = keeper.now();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Known who = known.get(player.getUUID());
            if (who == null) {
                continue;
            }
            who.ping.see(player.connection.latency());
            Arrival arrival = who.arrival;
            if (arrival != null && (arrival.ground >= 0 && now - arrival.last > SETTLED || now - arrival.began > GIVE_UP)) {
                who.arrival = null;
                Map<String, Object> map = place(player);
                map.put("ground_s", arrival.ground < 0 ? -1 : Round.one(arrival.ground - arrival.began));
                map.put("view_s", arrival.last < 0 ? -1 : Round.one(arrival.last - arrival.began));
                map.put("chunks", arrival.chunks);
                keeper.tell("arrived", false, 0, () -> map);
            }
        }
    }

    /** Everybody who is on, for the minute's line. */
    List<Map<String, Object>> describe(MinecraftServer server) {
        List<Map<String, Object>> all = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Map<String, Object> map = place(player);
            Known who = known.get(player.getUUID());
            if (who != null) {
                map.put("ping", who.ping.take());
            }
            Connection connection = player.connection.getConnection();
            map.put("sent", Math.round(connection.getAverageSentPackets()));
            Journal.ask(player, map::put);
            all.add(map);
        }
        return all;
    }

    static Map<String, Object> place(ServerPlayer player) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("who", player.getScoreboardName());
        map.put("world", player.level().dimension().location().toString());
        map.put("x", player.getBlockX());
        map.put("y", player.getBlockY());
        map.put("z", player.getBlockZ());
        return map;
    }
}
