package com.ascension.compat.sable.internal;

import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import dev.ryanhcode.sable.util.SableNBTUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Moves a ship from one level to another, crew and all, keeping its orientation: the one thing
 * Sable has no call for, and the thing a ship flying from a planet into space needs.
 *
 * <p><strong>Through Sable's own save and load.</strong> A ship whose chunks unload is written out
 * by {@code SubLevelSerializer.toData} and read back by {@code fullyLoad}, so its blocks, block
 * entities and Create machinery survive that round trip every day. Moving a ship is the same round
 * trip with a different level on the far side: save the ship and everything attached to it (its
 * loading dependency chain, as Sable's {@code SubLevelHoldingChunkMap} does), take it out of the
 * source level, rewrite each saved pose to the destination, refile its blocks for the destination's
 * height range ({@link PlotSections#restacked}), and load it there. Players aboard move by the same
 * offset, so they stand where they stood.
 *
 * <p><strong>Its entities go with it.</strong> Sable's save holds blocks only. The entities living
 * inside a ship (Aeronautics' spinning propellers, Create contraptions and glue, seats, item frames)
 * are kept by the level, and taking a ship out of a level kills or drops them. So they are saved
 * and taken out first, and added back on the far side at the same place inside the ship: a ship's
 * storage slot has the same coordinates in every level.
 *
 * <p><strong>Internal Sable code, so version-pinned.</strong> The serializer is not in Sable's
 * {@code api} package. {@code sable_version_range} admits only the versions this was read against.
 *
 * <p><strong>Checked before anything moves.</strong> A saved ship remembers its storage slot (its
 * plot), and loading into a level where that slot is taken would fail halfway, with the ship
 * already gone from the source. So every part's slot is checked free in the destination first,
 * and the transfer is refused whole if any is not. New ships are given slots free in every level
 * ({@code SubLevelContainerMixin}, ADR-0016), so only ships built before this jar was installed
 * can still meet a taken slot. Should Sable still fail to load a part, the ship is put back where
 * it was.
 */
public final class ShipTransfer {

    private static final Logger LOGGER = LoggerFactory.getLogger(ShipTransfer.class);

    /** How far outside a ship's bounds a player still counts as aboard (standing on the deck). */
    private static final double ABOARD_MARGIN = 1.5;

    /**
     * The fastest a ship may be going as it comes out the other side, in blocks a second. A ship
     * leaves the chunks that were readied for it within seconds, and the crew's own chunks need
     * longer than that over ground that has never been generated; slower, they keep up. A ship
     * going faster is slowed to this at the crossing and speeds up again under its own power.
     * 64 at first; 32 from 2026-12-15 (Sanchit: "we can reduce the speed more than 64").
     */
    static final double MAX_ARRIVAL_SPEED = 32.0;

    /** How many seconds of its flight the readied area runs ahead of the ship. */
    private static final double LOOKAHEAD_SECONDS = 2.0;

    /** Chunks readied beyond the ship's bounds on every side: it turns and drifts while it waits. */
    private static final int MARGIN_CHUNKS = 2;

    /** A readied area above this many chunks drops the look-ahead (a huge ship still gets its own chunks). */
    private static final int MAX_ARRIVAL_CHUNKS = 400;

    private ShipTransfer() {
    }

    /**
     * A ship about to cross: the ship, everything that loads with it (the ship first), and the
     * players aboard. Gathered once, for one crossing, and never kept.
     */
    record Boarding(ServerSubLevel ship, List<ServerSubLevel> parts, List<ServerPlayer> crew) {
    }

    /**
     * A player who comes after a ship that has already crossed: who, which part of the ship they
     * stood on, where they stood in that part's own frame (so they land on the deck of a ship that
     * has moved on in the meantime), the plain shifted spot to use if the part is not found, and the
     * seat they were sitting in, if any (the block's place in the ship's own storage, which a crossing
     * keeps), so they can be sat down again when they arrive.
     */
    record Follower(UUID player, UUID part, Vec3 local, Vec3 fallback, @Nullable BlockPos seat) {
    }

    /** Create's seat entity, the thing a player rides when they sit in one of its seats; named, not linked, as Create is not a dependency here. */
    private static final ResourceLocation SEAT_ENTITY = ResourceLocation.fromNamespaceAndPath("create", "seat");

    /** The block of the seat {@code member} is sitting in, or null if they are not in one of Create's seats. */
    @Nullable
    static BlockPos seatOf(ServerPlayer member) {
        Entity vehicle = member.getVehicle();
        if (vehicle != null && SEAT_ENTITY.equals(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()))) {
            return vehicle.blockPosition();
        }
        return null;
    }

    /** Gathers {@code ship}, its attached parts and its crew. */
    static Boarding board(ServerSubLevel ship) {
        List<ServerSubLevel> parts = new ArrayList<>(SubLevelHelper.getLoadingDependencyChain(ship));
        parts.remove(ship);
        parts.add(0, ship);
        List<ServerPlayer> crew = new ArrayList<>();
        for (ServerPlayer player : ship.getLevel().players()) {
            if (parts.stream().anyMatch(part -> aboard(part.boundingBox(), player.position()))) {
                crew.add(player);
            }
        }
        return new Boarding(ship, List.copyOf(parts), List.copyOf(crew));
    }

    /**
     * The chunks that must be ticking in the destination before this ship comes out there with its
     * origin at {@code destination}: under every part of it, a margin around, and the way ahead.
     * See {@link ArrivalArea} for why.
     */
    static ArrivalArea arrivalArea(Boarding boarding, Vec3 destination) {
        Vec3 offset = destination.subtract(toVec3(boarding.ship().logicalPose().position()));
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (ServerSubLevel part : boarding.parts()) {
            BoundingBox3dc bounds = part.boundingBox();
            minX = Math.min(minX, bounds.minX());
            maxX = Math.max(maxX, bounds.maxX());
            minZ = Math.min(minZ, bounds.minZ());
            maxZ = Math.max(maxZ, bounds.maxZ());
        }
        org.joml.Vector3dc velocity = boarding.ship().latestLinearVelocity;
        double[] cruising = ArrivalArea.capped(velocity.x(), velocity.y(), velocity.z(), MAX_ARRIVAL_SPEED);
        ArrivalArea area = ArrivalArea.around(minX + offset.x, maxX + offset.x, minZ + offset.z, maxZ + offset.z,
                cruising[0], cruising[2], LOOKAHEAD_SECONDS, MARGIN_CHUNKS);
        if (area.chunkCount() > MAX_ARRIVAL_CHUNKS) {
            area = ArrivalArea.around(minX + offset.x, maxX + offset.x, minZ + offset.z, maxZ + offset.z,
                    0.0, 0.0, 0.0, MARGIN_CHUNKS);
        }
        return area;
    }

    /** The ship whose bounds contain {@code position}, with a little margin for standing on top. */
    @Nullable
    static ServerSubLevel shipAround(ServerLevel level, Vec3 position) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships == null) {
            return null;
        }
        for (ServerSubLevel ship : ships.getAllSubLevels()) {
            if (aboard(ship.boundingBox(), position)) {
                return ship;
            }
        }
        return null;
    }

    /**
     * Carries the boarded ship, everything attached to it and everyone aboard, to {@code target}
     * with the ship's origin at {@code destination}. Returns null on success, or why not.
     *
     * <p>This is the raw move and does not wait for anything: into chunks that are not ticking, Sable
     * parks the ship at once, and the crew is brought in the same tick. A crossing goes through
     * {@link ShipCrossings}, which readies the far side first, moves the ship alone and brings the
     * crew once the ship has held (ADR-0035).
     */
    @Nullable
    static Component carry(Boarding boarding, ServerLevel target, Vec3 destination) {
        List<Follower> followers = new ArrayList<>();
        Component refusal = moveShip(boarding, target, destination, followers);
        if (refusal == null) {
            bringCrew(target.getServer(), target.dimension(), followers);
        }
        return refusal;
    }

    /**
     * Moves the ship, everything attached to it and the entities inside it, but not the players:
     * they are left where they stood and described in {@code followers}, for {@link #bringCrew}.
     * Returns null on success, or why not; on a refusal nothing has moved.
     */
    @Nullable
    static Component moveShip(Boarding boarding, ServerLevel target, Vec3 destination, List<Follower> followers) {
        ServerLevel source = boarding.ship().getLevel();
        ServerSubLevelContainer sourceShips = SubLevelContainer.getContainer(source);
        ServerSubLevelContainer targetShips = SubLevelContainer.getContainer(target);
        if (sourceShips == null || targetShips == null) {
            return Component.literal("Ships cannot exist in " + target.dimension().location() + ".");
        }
        Vec3 offset = destination.subtract(toVec3(boarding.ship().logicalPose().position()));

        List<UUID> chain = boarding.parts().stream().map(ServerSubLevel::getUniqueId).toList();
        List<SubLevelData> saved = new ArrayList<>();
        List<SubLevelData> moved = new ArrayList<>();
        for (ServerSubLevel part : boarding.parts()) {
            SubLevelData data = SubLevelSerializer.toData(part, chain);
            CompoundTag plot = data.fullTag().getCompound("plot");
            // Sable's occupancy record, not just the loaded ships: a ship parked out of range is
            // unloaded but still owns its slot, and loading over it would cost that ship its place.
            if (targetShips.getOccupancy().get(targetShips.getIndex(plot.getInt("plot_x"), plot.getInt("plot_z")))) {
                return Component.literal("Another ship holds this ship's storage slot in "
                        + target.dimension().location() + "; not moved.");
            }
            SubLevelData there = relocated(data, offset, source, target);
            if (there == null) {
                return Component.literal("This ship does not fit within the height of "
                        + target.dimension().location() + "; not moved.");
            }
            saved.add(data);
            moved.add(there);
        }

        // Where each player stands on the ship, in the ship's own frame, taken before it leaves.
        for (ServerPlayer member : boarding.crew()) {
            ServerSubLevel under = boarding.parts().stream()
                    .filter(part -> aboard(part.boundingBox(), member.position())).findFirst().orElse(boarding.ship());
            followers.add(new Follower(member.getUUID(), under.getUniqueId(),
                    under.logicalPose().transformPositionInverse(member.position()), member.position().add(offset), seatOf(member)));
        }
        boarding.crew().forEach(Entity::stopRiding);
        List<CompoundTag> cargo = takeEntities(source, boarding.parts());
        // A copy on disk before anything is taken out of the source level: if the crossing goes wrong
        // an operator can put the ship back (ShipLedger).
        ShipLedger.keep(source.getServer(), boarding.ship().getUniqueId(), source.dimension(), target.dimension(), saved, cargo);
        target.getChunkAt(BlockPos.containing(destination));
        boarding.parts().forEach(part -> sourceShips.removeSubLevel(part, SubLevelRemovalReason.REMOVED));

        List<ServerSubLevel> loaded = new ArrayList<>();
        for (SubLevelData data : moved) {
            ServerSubLevel part = SubLevelSerializer.fullyLoad(target, data);
            if (part == null) {
                putBack(source, saved, cargo, targetShips, loaded);
                followers.clear();
                return Component.literal("Sable could not load this ship in " + target.dimension().location()
                        + ", so it stayed where it was; see the server log.");
            }
            loaded.add(part);
        }
        loaded.forEach(ShipBerths::follow);
        addEntities(target, cargo);
        return null;
    }

    /**
     * Brings players to a ship that has crossed, each onto the spot of the ship they stood on, found
     * from the ship's pose now (it may have moved since) and not from where they were. A player who
     * has left the server is skipped. Their fall is forgotten, so waiting in the open air costs nothing.
     */
    static void bringCrew(MinecraftServer server, ResourceKey<Level> targetKey, List<Follower> followers) {
        ServerLevel target = server.getLevel(targetKey);
        if (target == null) {
            return;
        }
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(target);
        for (Follower follower : followers) {
            ServerPlayer member = server.getPlayerList().getPlayer(follower.player());
            if (member == null || !member.isAlive()) {
                continue;
            }
            Vec3 there = follower.fallback();
            if (ships != null && ships.getSubLevel(follower.part()) instanceof ServerSubLevel part) {
                there = part.logicalPose().transformPosition(follower.local());
            }
            member.teleportTo(target, there.x, there.y, there.z, member.getYRot(), member.getXRot());
            member.fallDistance = 0.0F;
            member.removeEffect(MobEffects.SLOW_FALLING);
            if (follower.seat() != null) {
                sitAgain(target, member, follower.seat());
            }
        }
    }

    /**
     * Sits {@code member} down in the seat they were in, as a right-click with an empty hand does. The crossing
     * stands a rider up (a seat's entity cannot cross with its passenger, and is gone once it is empty), and a pilot
     * who found themselves on their feet on the deck of a ship that is still flying would have to sit again by hand.
     * Nothing happens if the block is no longer a Create seat there. An empty seat entity that crossed with the ship
     * and has not yet cleared itself (a raw carry brings the crew in the same tick) is cleared first, or the seat
     * would count as taken.
     */
    private static void sitAgain(ServerLevel level, ServerPlayer member, BlockPos seat) {
        ResourceLocation block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(seat).getBlock());
        if (!block.getNamespace().equals("create") || !block.getPath().endsWith("_seat")) {
            return;
        }
        for (Entity left : level.getEntities((Entity) null, new AABB(seat), e -> SEAT_ENTITY.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) && !e.isVehicle())) {
            left.discard();
        }
        member.setShiftKeyDown(false);
        member.gameMode.useItemOn(member, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(seat), Direction.UP, seat, false));
    }

    /**
     * Saves and removes every entity living inside the ship's parts, players aside (they are crew).
     * Removed as having changed dimension, so nothing treats them as destroyed. Saved whole, riders
     * included, by their root.
     */
    private static List<CompoundTag> takeEntities(ServerLevel level, List<ServerSubLevel> parts) {
        List<CompoundTag> cargo = new ArrayList<>();
        for (ServerSubLevel part : parts) {
            ChunkPos min = part.getPlot().getChunkMin();
            ChunkPos max = part.getPlot().getChunkMax();
            AABB plot = new AABB(min.getMinBlockX(), level.getMinBuildHeight(), min.getMinBlockZ(),
                    max.getMaxBlockX() + 1, level.getMaxBuildHeight(), max.getMaxBlockZ() + 1);
            for (Entity entity : level.getEntities((Entity) null, plot, e -> !(e instanceof Player) && !e.isPassenger())) {
                CompoundTag tag = new CompoundTag();
                if (entity.save(tag)) {
                    cargo.add(tag);
                }
                entity.getPassengersAndSelf().forEach(each -> each.remove(Entity.RemovalReason.CHANGED_DIMENSION));
            }
        }
        return cargo;
    }

    /** Adds saved entities back at the place inside the ship they were saved from. */
    static void addEntities(ServerLevel level, List<CompoundTag> cargo) {
        for (CompoundTag tag : cargo) {
            Entity entity = EntityType.loadEntityRecursive(tag, level, loaded -> loaded);
            if (entity == null || !level.tryAddFreshEntityWithPassengers(entity)) {
                LOGGER.warn("Could not bring entity {} along with its ship into {}",
                        tag.getString("id"), level.dimension().location());
            }
        }
    }

    /**
     * Undoes a crossing that failed halfway: parts already loaded on the far side are taken out
     * again, and the ship and its entities go back where they were saved from.
     */
    private static void putBack(ServerLevel source, List<SubLevelData> saved, List<CompoundTag> cargo,
            ServerSubLevelContainer targetShips, List<ServerSubLevel> loaded) {
        loaded.forEach(part -> targetShips.removeSubLevel(part, SubLevelRemovalReason.REMOVED));
        for (SubLevelData data : saved) {
            if (SubLevelSerializer.fullyLoad(source, data) == null) {
                LOGGER.error("Ship part {} could not be put back into {} after a failed crossing; it is lost",
                        data.uuid(), source.dimension().location());
            }
        }
        addEntities(source, cargo);
    }

    static boolean aboard(BoundingBox3dc bounds, Vec3 position) {
        return position.x >= bounds.minX() - ABOARD_MARGIN && position.x <= bounds.maxX() + ABOARD_MARGIN
                && position.y >= bounds.minY() - ABOARD_MARGIN && position.y <= bounds.maxY() + ABOARD_MARGIN
                && position.z >= bounds.minZ() - ABOARD_MARGIN && position.z <= bounds.maxZ() + ABOARD_MARGIN;
    }

    /**
     * The same saved ship with its pose moved by {@code offset}, orientation unchanged, and its
     * blocks filed the way {@code target} reads them. Null if they would not fit there.
     */
    @Nullable
    private static SubLevelData relocated(SubLevelData data, Vec3 offset, ServerLevel source, ServerLevel target) {
        CompoundTag tag = data.fullTag().copy();
        CompoundTag plot = PlotSections.restacked(tag.getCompound("plot"), source, target);
        if (plot == null) {
            return null;
        }
        tag.put("plot", plot);
        if (tag.contains("linear_velocity")) {
            org.joml.Vector3d velocity = SableNBTUtils.readVector3d(tag.getCompound("linear_velocity"));
            double[] slowed = ArrivalArea.capped(velocity.x, velocity.y, velocity.z, MAX_ARRIVAL_SPEED);
            if (slowed[0] != velocity.x || slowed[1] != velocity.y || slowed[2] != velocity.z) {
                LOGGER.info("Ship {} slowed from {} to {} blocks a second for the crossing", data.uuid(),
                        Math.round(velocity.length()), Math.round(MAX_ARRIVAL_SPEED));
                tag.put("linear_velocity", SableNBTUtils.writeVector3d(new org.joml.Vector3d(slowed[0], slowed[1], slowed[2])));
            }
        }
        Pose3d pose = SableNBTUtils.readPose3d(tag.getCompound("pose"));
        pose.position().add(offset.x, offset.y, offset.z);
        tag.put("pose", SableNBTUtils.writePose3d(pose));
        return new SubLevelData(data.uuid(), data.bounds(), pose, data.dependencies(), tag);
    }

    private static Vec3 toVec3(org.joml.Vector3dc vector) {
        return new Vec3(vector.x(), vector.y(), vector.z());
    }
}
