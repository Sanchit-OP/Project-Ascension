package com.ascension.compat.sable.internal;

import com.ascension.compat.sable.AscensionCompatSable;
import com.ascension.worlds.api.Planet;
import com.ascension.worlds.api.SpaceTravel;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

/**
 * The airship road to space (ADR-0015): a ship that climbs past a planet's build height is carried
 * out into space, crew and all, and a ship that reaches a planet's body in space is carried down to
 * that planet's sky.
 *
 * <p><strong>The same line players cross.</strong> Where a ship goes is asked of ascension-worlds
 * ({@link SpaceTravel}), so it comes out in space where a player rising on foot would, along the
 * line it was flying, and comes down over the spot its pilot last left from. Its riders stay
 * aboard: the carrier registered here tells worlds not to move them on its own.
 *
 * <p><strong>Once a second, ships only.</strong> The ships loaded in each planet's sky and in space
 * are checked against their line once a second: a short list of ships, never a search of the world
 * (ADR-0007). Climbing past the line takes a ship several seconds anyway.
 *
 * <p><strong>The crossing itself waits for the far side</strong> ({@link ShipCrossings}): a ship
 * over its line asks for the chunks it will need on the other side and goes once they are ticking,
 * so a ship bigger than a chunk, or a fast one, is not parked by Sable the moment it arrives. A
 * refused crossing (Sable cannot load the ship on the far side) is told to the crew and logged there.
 */
public final class ShipVoyages {

    private static final int CHECK_INTERVAL_TICKS = 20;

    private ShipVoyages() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ShipVoyages::onServerTick);
        ShipCrossings.register();
        SpaceTravel.registerCarrier(
                ResourceLocation.fromNamespaceAndPath(AscensionCompatSable.MOD_ID, "ship"), ShipVoyages::aboard);
    }

    /** Anyone standing on a ship goes when the ship goes. */
    private static boolean aboard(ServerPlayer player) {
        return ShipTransfer.shipAround(player.serverLevel(), player.position()) != null;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        ServerLevel space = server.getLevel(SpaceTravel.SPACE);
        if (space == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level == space) {
                checkDescents(server, space);
            } else {
                SpaceTravel.planetWithSurface(server, level.dimension())
                        .ifPresent(planet -> checkAscents(level, planet, space));
            }
        }
    }

    private static void checkAscents(ServerLevel surface, Planet planet, ServerLevel space) {
        double ceiling = surface.getMaxBuildHeight();
        for (ServerSubLevel ship : shipsIn(surface)) {
            if (gone(ship) || ship.logicalPose().position().y() < ceiling || ShipCrossings.isPending(ship.getUniqueId())) {
                continue;
            }
            ShipTransfer.Boarding boarding = ShipTransfer.board(ship);
            Vector3dc velocity = ship.latestLinearVelocity;
            ServerPlayer pilot = pilotOf(boarding);
            float heading = ShipHeading.yaw(velocity.x(), velocity.z(), pilot == null ? 0.0F : pilot.getYRot());
            // Where it comes out is settled now; the carry itself waits for the chunks there.
            ShipCrossings.request(boarding, space, SpaceTravel.arrivalInSpace(planet, heading), ShipCrossings.Kind.ASCENT);
        }
    }

    private static void checkDescents(MinecraftServer server, ServerLevel space) {
        for (ServerSubLevel ship : shipsIn(space)) {
            if (gone(ship) || ShipCrossings.isPending(ship.getUniqueId())) {
                continue;
            }
            Vector3dc at = ship.logicalPose().position();
            Planet planet = SpaceTravel.planetUnder(server, at.x(), at.z()).orElse(null);
            ServerLevel surface = planet == null ? null : server.getLevel(planet.surface());
            if (surface == null) {
                continue;
            }
            ShipTransfer.Boarding boarding = ShipTransfer.board(ship);
            Vec3 destination = SpaceTravel.arrivalAbove(surface, pilotOf(boarding));
            ShipCrossings.request(boarding, surface, destination, ShipCrossings.Kind.DESCENT);
        }
    }

    /** Whoever was found aboard first, if anyone: their facing and their way home stand for the ship's. */
    @Nullable
    private static ServerPlayer pilotOf(ShipTransfer.Boarding boarding) {
        return boarding.crew().isEmpty() ? null : boarding.crew().get(0);
    }

    /** A copy: carrying a ship takes it, and everything attached to it, out of the live list. */
    private static List<ServerSubLevel> shipsIn(ServerLevel level) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
        return ships == null ? List.of() : List.copyOf(ships.getAllSubLevels());
    }

    /** Already carried during this check, attached to a ship that went before it. */
    private static boolean gone(ServerSubLevel ship) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(ship.getLevel());
        return ships == null || ships.getSubLevel(ship.getUniqueId()) != ship;
    }
}
