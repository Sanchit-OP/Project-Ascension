package com.ascension.compat.sable.internal;

import com.ascension.worlds.api.Planet;
import com.ascension.worlds.api.SpaceTravel;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A crossing in two steps: get the far side ready, then carry the ship.
 *
 * <p><strong>Why two steps.</strong> Sable keeps a ship loaded only while every chunk under its
 * bounding box is ticking, and parks it the moment one is not. Carrying a ship straight into a
 * level where only one chunk was loaded parked it at once: a ship bigger than a chunk, or fast
 * enough to leave the chunk it came out in, vanished from the world with its crew standing on
 * nothing (alpha.3 test, 2026-12). So the ship stays where it is, over the line, while the chunks it
 * will need on the far side ({@link ArrivalArea}) are asked for with short-lived tickets, and goes
 * once they are all ticking. The tickets are kept alive a while after it arrives, until the crew's
 * own chunk tickets there have taken over.
 *
 * <p><strong>State kept</strong> is plain: a ship id, two dimension keys, numbers and a start tick
 * for each ship waiting, dropped the moment the ship crosses, no longer qualifies or is gone, and
 * emptied when the server stops (ADR-0007). The tickets expire on their own.
 */
public final class ShipCrossings {

    /** What makes a ship cross, so a waiting ship can be checked to still want to. */
    enum Kind {
        /** Climbing past the planet's build height. */
        ASCENT,
        /** Reaching a planet's body in space. */
        DESCENT,
        /** Asked for by a command: no condition to keep. */
        MANUAL
    }

    private record Pending(UUID ship, ResourceKey<Level> source, ResourceKey<Level> target, Vec3 destination,
            ArrivalArea area, Kind kind, long since) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(ShipCrossings.class);

    /** How long a ticket lives without being asked for again: 30 seconds. */
    private static final int TICKET_LIFESPAN_TICKS = 600;

    private static final TicketType<ChunkPos> ARRIVAL =
            TicketType.create("ascension_ship_arrival", Comparator.comparingLong(ChunkPos::toLong), TICKET_LIFESPAN_TICKS);

    /** Waiting ships are looked at this often (four times a second). */
    private static final int CHECK_INTERVAL_TICKS = 5;

    /** The tickets are asked for again this often while a ship waits (every five seconds). */
    private static final int REFRESH_INTERVAL_TICKS = 100;

    /** The crew is told what is happening once a ship has waited this long (two seconds). */
    private static final int NOTICE_AFTER_TICKS = 40;

    /** A crossing whose far side is still not ticking after this long goes anyway (forty seconds). */
    private static final int GIVE_UP_AFTER_TICKS = 800;

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /** Ships whose refused crossing is already in the log, so one stuck ship logs once. */
    private static final Set<UUID> LOGGED_REFUSALS = new HashSet<>();

    private ShipCrossings() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ShipCrossings::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            PENDING.clear();
            LOGGED_REFUSALS.clear();
        });
    }

    static boolean isPending(UUID ship) {
        return PENDING.containsKey(ship);
    }

    /**
     * Starts getting the far side ready for {@code boarding} to cross into {@code target} with its
     * origin at {@code destination}. Does nothing if that ship is already waiting. Returns how many
     * chunks will have to tick there.
     */
    static int request(ShipTransfer.Boarding boarding, ServerLevel target, Vec3 destination, Kind kind) {
        ServerSubLevel ship = boarding.ship();
        if (PENDING.containsKey(ship.getUniqueId())) {
            return PENDING.get(ship.getUniqueId()).area().chunkCount();
        }
        MinecraftServer server = target.getServer();
        ArrivalArea area = ShipTransfer.arrivalArea(boarding, destination);
        PENDING.put(ship.getUniqueId(), new Pending(ship.getUniqueId(), ship.getLevel().dimension(),
                target.dimension(), destination, area, kind, server.getTickCount()));
        hold(target, area);
        LOGGER.info("Ship {} waits to cross into {} at {}: {} chunks to ready ({} by {})", ship.getUniqueId(),
                target.dimension().location(), destination, area.chunkCount(), area.width(), area.depth());
        return area.chunkCount();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (PENDING.isEmpty() || server.getTickCount() % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        for (Pending pending : List.copyOf(PENDING.values())) {
            advance(server, pending);
        }
    }

    private static void advance(MinecraftServer server, Pending pending) {
        ServerLevel source = server.getLevel(pending.source());
        ServerLevel target = server.getLevel(pending.target());
        ServerSubLevel ship = source == null ? null : shipIn(source, pending.ship());
        if (ship == null || target == null || !stillWanted(server, source, ship, pending)) {
            PENDING.remove(pending.ship());
            return;
        }
        long waited = server.getTickCount() - pending.since();
        if (waited > 0 && waited % REFRESH_INTERVAL_TICKS < CHECK_INTERVAL_TICKS) {
            hold(target, pending.area());
        }
        int ready = readyChunks(target, pending.area());
        boolean allReady = ready == pending.area().chunkCount();
        boolean givingUp = waited >= GIVE_UP_AFTER_TICKS;
        if (!allReady && !givingUp) {
            if (waited >= NOTICE_AFTER_TICKS && waited % NOTICE_AFTER_TICKS < CHECK_INTERVAL_TICKS) {
                Component notice = Component.literal("Preparing the crossing: " + ready + " of "
                        + pending.area().chunkCount() + " chunks ready.");
                ShipTransfer.board(ship).crew().forEach(member -> member.displayClientMessage(notice, true));
            }
            return;
        }
        PENDING.remove(pending.ship());
        if (givingUp && !allReady) {
            LOGGER.warn("Ship {}: only {} of {} chunks were ticking in {} after {} seconds; crossing anyway",
                    pending.ship(), ready, pending.area().chunkCount(), pending.target().location(), waited / 20);
        }
        cross(server, ship, target, pending, waited);
    }

    private static void cross(MinecraftServer server, ServerSubLevel ship, ServerLevel target, Pending pending, long waited) {
        ShipTransfer.Boarding boarding = ShipTransfer.board(ship);
        if (pending.kind() == Kind.ASCENT) {
            // Remembered as they leave, so the ship that brings them back comes down over this spot.
            boarding.crew().forEach(SpaceTravel::noteDeparture);
        }
        Component refusal = ShipTransfer.carry(boarding, target, pending.destination());
        // Asked for again so the chunks outlive the move by their full lifespan, not what was left.
        hold(target, pending.area());
        UUID id = ship.getUniqueId();
        if (refusal == null) {
            LOGGED_REFUSALS.remove(id);
            LOGGER.info("Ship {} crossed into {} after waiting {} ticks ({} chunks ready)", id,
                    pending.target().location(), waited, pending.area().chunkCount());
            return;
        }
        boarding.crew().forEach(member -> member.displayClientMessage(refusal, true));
        if (LOGGED_REFUSALS.add(id)) {
            LOGGER.warn("Ship {} cannot cross out of {}: {}", id, pending.source().location(), refusal.getString());
        }
    }

    /** Asks for every chunk of {@code area} to tick, for the tickets' lifespan from now. */
    private static void hold(ServerLevel level, ArrivalArea area) {
        for (int[] centre : area.ticketCentres()) {
            ChunkPos at = new ChunkPos(centre[0], centre[1]);
            level.getChunkSource().addRegionTicket(ARRIVAL, at, ArrivalArea.TICKET_REACH + 1, at);
        }
    }

    private static int readyChunks(ServerLevel level, ArrivalArea area) {
        int ready = 0;
        for (int x = area.minChunkX(); x <= area.maxChunkX(); x++) {
            for (int z = area.minChunkZ(); z <= area.maxChunkZ(); z++) {
                if (level.getChunkSource().isPositionTicking(ChunkPos.asLong(x, z))) {
                    ready++;
                }
            }
        }
        return ready;
    }

    /** Whether the ship is still doing what made it want to cross. */
    private static boolean stillWanted(MinecraftServer server, ServerLevel source, ServerSubLevel ship, Pending pending) {
        return switch (pending.kind()) {
            case MANUAL -> true;
            case ASCENT -> ship.logicalPose().position().y() >= source.getMaxBuildHeight();
            case DESCENT -> {
                org.joml.Vector3dc at = ship.logicalPose().position();
                Planet planet = SpaceTravel.planetUnder(server, at.x(), at.z()).orElse(null);
                yield planet != null && planet.surface().equals(pending.target());
            }
        };
    }

    @Nullable
    private static ServerSubLevel shipIn(ServerLevel level, UUID id) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
        return ships == null || !(ships.getSubLevel(id) instanceof ServerSubLevel ship) ? null : ship;
    }
}
