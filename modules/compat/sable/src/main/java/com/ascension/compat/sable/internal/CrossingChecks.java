package com.ascension.compat.sable.internal;

import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A development aid, dormant unless a file named {@code crossing-checks.txt} sits in the game directory: on a dedicated server it
 * builds a 40 by 40 platform (three chunks wide) in the Overworld, makes it a Sable ship, puts {@value #CREW} stand-in players on
 * its deck at three different places, and one more standing on a platform of their own beside it, and sends the ship, as a real
 * crossing, into space over the Moon, where {@link ShipVoyages} then takes it down to the Moon by itself.
 * It asks what ADR-0035 and Sanchit's "ship first, then the player" (2026-12-15) promise: the ship is across before its crew is
 * moved, and each of the crew then comes out on the ship at the spot of it where they stood, at both crossings; and (Sanchit,
 * 2026-12-15, "will the ship work with multiplayer on a single deck?") that all of them come at once, and that someone beside the
 * ship is left where they were. Prints {@code PASS} or {@code FAIL} lines tagged {@code [crossing-checks]} and stops the server. Run it in a
 * throwaway world: it leaves a ledger file and player files behind.
 */
public final class CrossingChecks {

    private static final String TRIGGER = "crossing-checks.txt";
    private static final BlockPos ORIGIN = new BlockPos(0, 200, 0);
    private static final int SIDE = 40;
    private static final Vec3 OVER_THE_MOON = new Vec3(4050.0, 0.0, 0.0);
    private static final ResourceKey<Level> SPACE = dimension("ascension_worlds:space");
    private static final ResourceKey<Level> MOON = dimension("ascension_worlds:moon");
    /** How many stand-in players stand on the deck. */
    static final int CREW = 3;
    private static final UUID[] STAND_INS = new UUID[CREW];
    private static final UUID BYSTANDER = UUID.nameUUIDFromBytes("OfflinePlayer:CrossingChecksBystander".getBytes(StandardCharsets.UTF_8));
    /** Where the bystander stands: on a platform of their own, six blocks off the ship's side. */
    /** A pilot who sits in a Create seat (if Create is here) at this spot of the platform, and rides in it through both crossings (Sanchit, 2026-12-15: a pilot is seated). */
    private static final UUID PILOT = UUID.nameUUIDFromBytes("OfflinePlayer:CrossingPilot".getBytes(StandardCharsets.UTF_8));
    private static final BlockPos SEAT = new BlockPos(36, 201, 6);
    private static final String SEAT_BLOCK = "create:white_seat";
    private static BlockPos seatInShip;
    private static boolean pilotCounted;
    private static boolean pilotSeatedAtStart;
    private static long pilotInSpace = -1;
    private static long pilotOnMoon = -1;
    private static boolean pilotSeatedInSpace;
    private static boolean pilotSeatedOnMoon;
    private static double pilotMissInSpace = Double.NaN;
    private static double pilotMissOnMoon = Double.NaN;
    private static final BlockPos BYSTANDER_PLATFORM = new BlockPos(44, 200, 18);
    private static final Vec3 BYSTANDER_SPOT = new Vec3(46.5, 202.0, 20.5);
    /** Where the three crew stand on the deck, as shares of the ship's width and length. */
    private static final double[][] DECK_SHARES = {{0.2, 0.2}, {0.5, 0.5}, {0.8, 0.7}};
    /** How close to the spot they stood on, in blocks, the crew must come out (the ship moves a little between the placing and the reading). */
    private static final double SPOT_TOLERANCE = 3.0;

    static {
        for (int i = 0; i < CREW; i++) {
            STAND_INS[i] = UUID.nameUUIDFromBytes(("OfflinePlayer:CrossingChecks" + (i == 0 ? "" : i)).getBytes(StandardCharsets.UTF_8));
        }
    }
    private static final int SETTLE_TICKS = 100;
    private static final int TIME_LIMIT_TICKS = 900;

    private static MinecraftServer server;
    private static boolean armed;
    private static int phase;
    private static int wait;
    private static int checks;
    private static int failures;

    private static UUID ship;
    /** Where each of the crew stands, in the ship's own frame. */
    private static final Vec3[] spots = new Vec3[CREW];
    private static long started;
    private static long shipInSpace = -1;
    private static long shipOnMoon = -1;
    private static final long[] crewInSpace = {-1, -1, -1};
    private static final long[] crewOnMoon = {-1, -1, -1};
    /** How far each came out from the spot they stood on, in blocks, read the tick they arrived, before the check stands them on the deck again. */
    private static final double[] missInSpace = {Double.NaN, Double.NaN, Double.NaN};
    private static final double[] missOnMoon = {Double.NaN, Double.NaN, Double.NaN};
    private static boolean crewMovedEarly;

    private CrossingChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        try {
            Files.deleteIfExists(trigger);
        } catch (IOException e) {
            return;
        }
        gameBus.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            armed = true;
            wait = SETTLE_TICKS;
        });
        gameBus.addListener(CrossingChecks::onTick);
    }

    private static ResourceKey<Level> dimension(String id) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(id));
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (!armed) {
            return;
        }
        try {
            step();
        } catch (RuntimeException e) {
            fail("the checks threw " + e);
            e.printStackTrace();
            finish();
        }
    }

    private static void step() {
        ServerLevel overworld = server.overworld();
        switch (phase) {
            case 0 -> {
                if (--wait > 0) {
                    return;
                }
                build(overworld);
                join(overworld);
                phase = 1;
                wait = 20;
            }
            case 1 -> {
                if (--wait > 0) {
                    return;
                }
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(overworld),
                        "sable assemble area 0 200 0 " + (SIDE - 1) + " 201 " + (SIDE - 1));
                phase = 2;
                wait = 20;
            }
            case 2 -> {
                if (--wait > 0) {
                    return;
                }
                startCrossing(overworld);
            }
            case 3 -> observe(overworld);
            default -> {
            }
        }
    }

    /** The platform's chunks stay loaded for the whole check; a chunk with no ticket is put away within seconds. */
    private static void forceChunks(ServerLevel level, boolean on) {
        for (int x = 0; x <= SIDE / 16 + 1; x++) {
            for (int z = 0; z <= SIDE / 16; z++) {
                level.setChunkForced(x, z, on);
            }
        }
    }

    private static void build(ServerLevel level) {
        forceChunks(level, true);
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                level.setBlock(ORIGIN.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(ORIGIN.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
        Block seat = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(SEAT_BLOCK));
        if (seat != Blocks.AIR) {
            level.setBlock(SEAT, seat.defaultBlockState(), 3);
        }
        // The bystander's own platform, clear of the ship's bounds (which the crossing counts "aboard" with a margin of a block and a half).
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(BYSTANDER_PLATFORM.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(BYSTANDER_PLATFORM.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
    }

    private static void join(ServerLevel level) {
        for (int i = 0; i < CREW; i++) {
            join(level, STAND_INS[i], "CrossingChecks" + (i == 0 ? "" : i));
        }
        join(level, BYSTANDER, "CrossingOutside");
        if (seated()) {
            join(level, PILOT, "CrossingPilot");
            server.getPlayerList().getPlayer(PILOT).moveTo(SEAT.getX() + 0.5, SEAT.getY() + 1.0, SEAT.getZ() + 0.5);
        }
        ServerPlayer bystander = server.getPlayerList().getPlayer(BYSTANDER);
        bystander.moveTo(BYSTANDER_SPOT.x, BYSTANDER_SPOT.y, BYSTANDER_SPOT.z);
    }

    private static boolean seated() {
        return BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(SEAT_BLOCK)) != Blocks.AIR;
    }

    /** The pilot sits down as a player does, by using the seat in the ship's own storage, and the ship's crew list is read as the crossing will read it. */
    private static void seatPilot(ServerSubLevel found) {
        if (!seated()) {
            log("no Create here: no seated pilot");
            return;
        }
        var plot = found.getPlot().getBoundingBox();
        ServerLevel level = found.getLevel();
        for (int x = plot.minX(); x <= plot.maxX() && seatInShip == null; x++) {
            for (int y = plot.minY(); y <= plot.maxY() && seatInShip == null; y++) {
                for (int z = plot.minZ(); z <= plot.maxZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(SEAT_BLOCK)) {
                        seatInShip = pos;
                        break;
                    }
                }
            }
        }
        ServerPlayer pilot = server.getPlayerList().getPlayer(PILOT);
        if (seatInShip == null || pilot == null) {
            fail("the seat is not in the ship");
            return;
        }
        BlockState state = level.getBlockState(seatInShip);
        // The whole path of a right-click with an empty hand (Create's seat answers on the item path, not on useWithoutItem).
        var result = pilot.gameMode.useItemOn(pilot, level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(seatInShip), Direction.UP, seatInShip, false));
        log("using the seat gave " + result + "; pilot in " + pilot.level().dimension().location() + ", alive " + pilot.isAlive() + ", shift " + pilot.isShiftKeyDown()
                + "; ship box " + found.boundingBox().minX() + ".." + found.boundingBox().maxX() + " y " + found.boundingBox().minY() + ".." + found.boundingBox().maxY()
                + "; crew " + ShipTransfer.board(found).crew().stream().map(p -> p.getGameProfile().getName()).toList()
                + "; entities at the seat " + level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(seatInShip).inflate(1.5), e -> true)
                        .stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()) + "@" + e.position()).toList());
        pilotSeatedAtStart = pilot.getVehicle() != null;
        pilotCounted = ShipTransfer.board(found).crew().stream().anyMatch(p -> p.getUUID().equals(PILOT));
        log("the pilot sat down in the seat at " + seatInShip.toShortString() + ": riding " + pilot.getVehicle() + " at " + pilot.position()
                + "; counted among the crew: " + pilotCounted);
    }

    private static void join(ServerLevel level, UUID id, String name) {
        GameProfile profile = new GameProfile(id, name);
        ServerPlayer player = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new StandInConnection(), player, CommonListenerCookie.createInitial(profile, false));
        player.setGameMode(GameType.SURVIVAL);
    }

    private static void startCrossing(ServerLevel overworld) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(overworld);
        ServerSubLevel found = ships == null ? null : ships.getAllSubLevels().stream().findFirst().orElse(null);
        if (found == null) {
            fail("no ship was assembled");
            finish();
            return;
        }
        ship = found.getUniqueId();
        BoundingBox3dc box = found.boundingBox();
        for (int i = 0; i < CREW; i++) {
            Vec3 deck = new Vec3(box.minX() + (box.maxX() - box.minX()) * DECK_SHARES[i][0], box.maxY() + 0.8,
                    box.minZ() + (box.maxZ() - box.minZ()) * DECK_SHARES[i][1]);
            spots[i] = found.logicalPose().transformPositionInverse(deck);
        }
        log("ship " + ship + " is " + Math.round(box.maxX() - box.minX()) + " blocks wide; " + CREW + " stand-ins are on its deck, one beside it");
        placeCrew(found);
        seatPilot(found);
        ServerLevel space = server.getLevel(SPACE);
        int chunks = ShipCrossings.request(ShipTransfer.board(found), space, OVER_THE_MOON, ShipCrossings.Kind.MANUAL);
        log("crossing asked for: " + chunks + " chunks to ready");
        started = server.getTickCount();
        phase = 3;
    }

    /** Sets every one of the crew that is in {@code found}'s level on their deck spot, wherever the ship has got to. */
    private static void placeCrew(ServerSubLevel found) {
        for (int i = 0; i < CREW; i++) {
            ServerPlayer player = server.getPlayerList().getPlayer(STAND_INS[i]);
            if (player != null && player.level() == found.getLevel()) {
                Vec3 at = found.logicalPose().transformPosition(spots[i]);
                player.moveTo(at.x, at.y, at.z);
            }
        }
    }

    private static void observe(ServerLevel overworld) {
        long now = server.getTickCount();
        ServerPlayer[] crew = new ServerPlayer[CREW];
        for (int i = 0; i < CREW; i++) {
            crew[i] = server.getPlayerList().getPlayer(STAND_INS[i]);
            if (crew[i] == null) {
                fail("stand-in " + i + " is gone");
                finish();
                return;
            }
        }
        ServerLevel space = server.getLevel(SPACE);
        ServerLevel moon = server.getLevel(MOON);
        ServerSubLevel inSpace = shipIn(space);
        ServerSubLevel onMoon = shipIn(moon);
        if (shipInSpace < 0 && inSpace != null) {
            shipInSpace = now;
        }
        if (shipOnMoon < 0 && onMoon != null) {
            shipOnMoon = now;
        }
        // Where each came out, read before the next paragraph stands them on the deck again: the stand-ins have no client to be carried along
        // by Sable, so they are set on their spots every tick the ship is in their level, which would otherwise hide where the crossing put them.
        for (int i = 0; i < CREW; i++) {
            ResourceKey<Level> where = crew[i].level().dimension();
            if (crewInSpace[i] < 0 && where.equals(SPACE)) {
                crewInSpace[i] = now;
                crewMovedEarly |= inSpace == null;
                missInSpace[i] = inSpace == null ? Double.NaN
                        : crew[i].position().distanceTo(inSpace.logicalPose().transformPosition(spots[i]));
            }
            if (crewOnMoon[i] < 0 && where.equals(MOON)) {
                crewOnMoon[i] = now;
                crewMovedEarly |= onMoon == null;
                missOnMoon[i] = onMoon == null ? Double.NaN
                        : crew[i].position().distanceTo(onMoon.logicalPose().transformPosition(spots[i]));
            }
        }
        ServerPlayer pilot = server.getPlayerList().getPlayer(PILOT);
        if (pilot != null && seatInShip != null) {
            ResourceKey<Level> where = pilot.level().dimension();
            if (pilotInSpace < 0 && where.equals(SPACE) && inSpace != null) {
                pilotInSpace = now;
                pilotSeatedInSpace = pilot.getVehicle() != null;
                pilotMissInSpace = pilot.position().distanceTo(inSpace.logicalPose().transformPosition(Vec3.atCenterOf(seatInShip)));
            }
            if (pilotOnMoon < 0 && where.equals(MOON) && onMoon != null) {
                pilotOnMoon = now;
                pilotSeatedOnMoon = pilot.getVehicle() != null;
                pilotMissOnMoon = pilot.position().distanceTo(onMoon.logicalPose().transformPosition(Vec3.atCenterOf(seatInShip)));
            }
        }
        for (int i = 0; i < CREW; i++) {
            ServerSubLevel alongside = shipIn(crew[i].serverLevel());
            if (alongside != null) {
                placeCrew(alongside);
                break;
            }
        }
        boolean allOnMoon = true;
        for (long at : crewOnMoon) {
            allOnMoon &= at >= 0;
        }
        long lastOnMoon = max(crewOnMoon);
        if ((allOnMoon && now - lastOnMoon > 40) || now - started > TIME_LIMIT_TICKS) {
            conclude(crew, space, now);
        }
    }

    private static long max(long[] values) {
        long best = Long.MIN_VALUE;
        for (long value : values) {
            best = Math.max(best, value);
        }
        return best;
    }

    private static long min(long[] values) {
        long best = Long.MAX_VALUE;
        for (long value : values) {
            best = Math.min(best, value);
        }
        return best;
    }

    private static boolean allWithin(double[] misses) {
        for (double miss : misses) {
            if (Double.isNaN(miss) || miss > SPOT_TOLERANCE) {
                return false;
            }
        }
        return true;
    }

    private static void conclude(ServerPlayer[] crew, ServerLevel space, long now) {
        int hold = CrewFollow.CONFIRM_TICKS - 2;
        expect("the ship crossed into space (tick " + shipInSpace + ")", shipInSpace >= 0);
        expect("all " + CREW + " crew followed it into space (ticks " + java.util.Arrays.toString(crewInSpace) + ")", min(crewInSpace) >= 0);
        expect("no one of the crew was moved before the ship was across", !crewMovedEarly);
        expect("every one came after the ship had held in space (" + (min(crewInSpace) - shipInSpace) + " to " + (max(crewInSpace) - shipInSpace)
                + " ticks later)", shipInSpace >= 0 && min(crewInSpace) - shipInSpace >= hold && max(crewInSpace) - shipInSpace <= CrewFollow.GIVE_UP_TICKS);
        expect("they all came in the same moment (spread " + (max(crewInSpace) - min(crewInSpace)) + " ticks)", max(crewInSpace) - min(crewInSpace) <= 1);
        expect("each came out within " + SPOT_TOLERANCE + " blocks of the spot they stood on, in space (misses "
                + java.util.Arrays.toString(missInSpace) + ")", allWithin(missInSpace));
        expect("the ship went on to the Moon by itself (tick " + shipOnMoon + ")", shipOnMoon >= 0);
        expect("all " + CREW + " crew followed it to the Moon (ticks " + java.util.Arrays.toString(crewOnMoon) + ")", min(crewOnMoon) >= 0);
        expect("every one came after the ship had held on the Moon (" + (min(crewOnMoon) - shipOnMoon) + " to " + (max(crewOnMoon) - shipOnMoon)
                + " ticks later)", shipOnMoon >= 0 && min(crewOnMoon) - shipOnMoon >= hold && max(crewOnMoon) - shipOnMoon <= CrewFollow.GIVE_UP_TICKS);
        expect("each came out within " + SPOT_TOLERANCE + " blocks of the spot they stood on, on the Moon (misses "
                + java.util.Arrays.toString(missOnMoon) + ")", allWithin(missOnMoon));
        expect("the ship is no longer in space", shipIn(space) == null);
        boolean allAliveOnMoon = true;
        for (ServerPlayer member : crew) {
            allAliveOnMoon &= member.isAlive() && member.level().dimension().equals(MOON);
        }
        expect("all the crew are alive and on the Moon", allAliveOnMoon);
        ServerPlayer bystander = server.getPlayerList().getPlayer(BYSTANDER);
        expect("the one standing beside the ship was left in the Overworld, where they stood",
                bystander != null && bystander.isAlive() && bystander.level().dimension().equals(Level.OVERWORLD)
                        && bystander.position().distanceTo(BYSTANDER_SPOT) < 1.0);
        if (seatInShip != null) {
            expect("the seated pilot was counted among the crew when the crossing began", pilotCounted);
            expect("they came into space (tick " + pilotInSpace + ", " + Math.round(pilotMissInSpace * 10) / 10.0 + " blocks from their seat)", pilotInSpace >= 0 && pilotMissInSpace < SPOT_TOLERANCE);
            expect("and were sitting in a seat there", pilotSeatedInSpace);
            expect("they came to the Moon (tick " + pilotOnMoon + ", " + Math.round(pilotMissOnMoon * 10) / 10.0 + " blocks from their seat)", pilotOnMoon >= 0 && pilotMissOnMoon < SPOT_TOLERANCE);
            expect("and were sitting in a seat there", pilotSeatedOnMoon);
        }
        expect("nothing is left waiting or following", ship != null && !ShipCrossings.isPending(ship));
        // Leave the world as found.
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevel left = shipIn(level);
            if (left != null) {
                SubLevelContainer.getContainer(level).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
            }
        }
        for (ServerPlayer member : crew) {
            server.getPlayerList().remove(member);
        }
        if (bystander != null) {
            server.getPlayerList().remove(bystander);
        }
        ServerPlayer seatedPilot = server.getPlayerList().getPlayer(PILOT);
        if (seatedPilot != null) {
            server.getPlayerList().remove(seatedPilot);
        }
        forceChunks(server.overworld(), false);
        log("finished after " + (now - started) + " ticks");
        finish();
    }

    private static ServerSubLevel shipIn(ServerLevel level) {
        ServerSubLevelContainer ships = level == null || ship == null ? null : SubLevelContainer.getContainer(level);
        return ships != null && ships.getSubLevel(ship) instanceof ServerSubLevel found ? found : null;
    }

    private static void finish() {
        armed = false;
        log("RESULT: " + checks + " checks, " + failures + " failures");
        server.halt(false);
    }

    private static void expect(String what, boolean ok) {
        checks++;
        if (ok) {
            log("PASS " + what);
        } else {
            failures++;
            log("FAIL " + what);
        }
    }

    private static void fail(String message) {
        checks++;
        failures++;
        log("FAIL " + message);
    }

    private static void log(String message) {
        System.out.println("[crossing-checks] " + message);
    }
}
