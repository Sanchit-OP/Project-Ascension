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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Whoever logs out aboard a ship in space is aboard it again at their next login: one stand-in player in a Create seat and one on the deck,
 * logged out and in again at once, after the ship has been put away, and after a restart of the server.
 *
 * <p>Off unless {@code login-checks.txt} is in the game folder. The first run ends with both logged out and leaves the file behind with
 * the ship's id in it, so the next start of the same server does the last part and takes everything away again.
 */
public final class LoginChecks {

    private static final String TRIGGER = "login-checks.txt";
    private static final BlockPos ORIGIN = new BlockPos(0, 200, 0);
    private static final int SIDE = 12;
    private static final BlockPos SEAT = new BlockPos(8, 202, 3);
    private static final String SEAT_BLOCK = "create:white_seat";
    /** Open space: outside every planet's reach. */
    private static final Vec3 OPEN_SPACE = new Vec3(900.0, 0.0, 700.0);
    private static final ResourceKey<Level> SPACE =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("ascension_worlds:space"));
    private static final ResourceKey<Level> MOON =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("ascension_worlds:moon"));
    private static ResourceKey<Level> shipLevel = SPACE;
    private static final UUID SEATED = id("LoginSeated");
    private static final UUID STANDING = id("LoginStanding");
    private static final UUID FRIEND = id("LoginFriend");
    private static final UUID[] WHO = {SEATED, STANDING};
    /** How far from the ship's middle somebody aboard can be. */
    private static final double ABOARD = SIDE + 4.0;
    private static final int WATCH_TICKS = 100;
    private static final int PUT_AWAY_LIMIT_TICKS = 1200;

    /** Where a ship comes out over the Moon: high enough that nothing is under its deck when it is destroyed five seconds later. */
    private static final Vec3 HIGH_OVER_THE_MOON = new Vec3(300.0, 290.0, 300.0);

    private enum Phase { SETTLE, ASSEMBLE, CROSS, FOLLOW, ABOARD, OUT_BRIEFLY, BACK, OUT_LONG, BACK_LATE, AFTER_RESTART, BACK_AFTER_RESTART, SHIP_WENT_ON, BACK_ON_THE_MOON, SHIP_GONE, BACK_AT_HOME }

    private static MinecraftServer server;
    private static boolean armed;
    private static Phase phase = Phase.SETTLE;
    private static int wait = 100;
    private static int checks;
    private static int failures;
    private static UUID ship;
    private static Vec3 standingSpot;
    private static final double[] firstSight = {Double.NaN, Double.NaN};

    private LoginChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        try {
            String said = Files.readString(trigger).trim();
            Files.delete(trigger);
            if (!said.isEmpty()) {
                ship = UUID.fromString(said);
                phase = Phase.AFTER_RESTART;
            }
        } catch (IOException e) {
            return;
        }
        gameBus.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            armed = true;
        });
        gameBus.addListener(LoginChecks::onTick);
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
        ServerLevel space = server.getLevel(SPACE);
        if (phase == Phase.FOLLOW || phase == Phase.ABOARD) {
            // In whichever world both are: a stand-in left alone would not be carried along, and not be counted among the crew.
            standOnDeck(server.overworld());
            standOnDeck(space);
        }
        measureFirstSight(server.getLevel(shipLevel));
        if (phase == Phase.OUT_LONG && shipIn(space) == null && wait > 1) {
            log("the ship was put away after " + (PUT_AWAY_LIMIT_TICKS - wait) + " ticks");
            wait = 1;
        }
        if (phase == Phase.SHIP_WENT_ON && wait > 60 && shipIn(server.getLevel(MOON)) != null) {
            wait = 60;
        }
        if (--wait > 0) {
            return;
        }
        ServerLevel overworld = server.overworld();
        switch (phase) {
            case SETTLE -> {
                forgetStandIns();
                build(overworld);
                join(SEATED, "LoginSeated").moveTo(SEAT.getX() + 0.5, SEAT.getY() + 1.0, SEAT.getZ() + 0.5);
                join(STANDING, "LoginStanding").moveTo(4.5, 202.0, 8.5);
                next(Phase.ASSEMBLE, 20);
            }
            case ASSEMBLE -> {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(overworld),
                        "sable assemble area 0 200 0 " + (SIDE - 1) + " 202 " + (SIDE - 1));
                next(Phase.CROSS, 20);
            }
            case CROSS -> {
                ServerSubLevelContainer ships = SubLevelContainer.getContainer(overworld);
                ServerSubLevel found = ships == null ? null : ships.getAllSubLevels().stream().findFirst().orElse(null);
                if (found == null) {
                    fail("no ship was assembled");
                    finish();
                    return;
                }
                ship = found.getUniqueId();
                BoundingBox3dc box = found.boundingBox();
                standingSpot = found.logicalPose().transformPositionInverse(new Vec3(box.minX() + 3.5, box.maxY() + 0.1, box.minZ() + 8.5));
                sitDown(found);
                standOnDeck(overworld);
                // What the game does every five minutes. The ship mod then remembers their place aboard in the Overworld's own list, and that
                // place is what a login in space used to be given (2026-12-15: a pilot found on Earth).
                server.getPlayerList().saveAll();
                expect("both are counted among the crew", ShipTransfer.board(found).crew().size() == WHO.length);
                ShipCrossings.request(ShipTransfer.board(found), space, OPEN_SPACE, ShipCrossings.Kind.MANUAL);
                next(Phase.FOLLOW, 200);
            }
            case FOLLOW -> next(Phase.ABOARD, 60);
            case ABOARD -> {
                look("before logging out", true);
                logOut();
                next(Phase.OUT_BRIEFLY, 20);
            }
            case OUT_BRIEFLY -> {
                logIn();
                look("the moment they are back, a second later", false);
                next(Phase.BACK, WATCH_TICKS);
            }
            case BACK -> {
                look("back after a second", true);
                logOut();
                next(Phase.OUT_LONG, PUT_AWAY_LIMIT_TICKS);
            }
            case OUT_LONG -> {
                logIn();
                look("the moment they are back, after the ship was put away", false);
                next(Phase.BACK_LATE, WATCH_TICKS);
            }
            case BACK_LATE -> {
                look("back after the ship was put away", true);
                logOut();
                try {
                    Files.writeString(FMLPaths.GAMEDIR.get().resolve(TRIGGER), ship.toString());
                } catch (IOException e) {
                    fail("could not leave the note for the next start: " + e);
                }
                finish();
            }
            case AFTER_RESTART -> {
                logIn();
                look("the moment they are back, after a restart", false);
                next(Phase.BACK_AFTER_RESTART, WATCH_TICKS);
            }
            case BACK_AFTER_RESTART -> {
                look("back after a restart", true);
                ServerSubLevel found = shipIn(space);
                // A friend stays aboard and takes the ship on: with nobody near it a ship is put away where it is.
                ServerPlayer friend = join(FRIEND, "LoginFriend");
                Vec3 deck = middle(found);
                friend.teleportTo(space, deck.x, deck.y, deck.z, 0.0F, 0.0F);
                // The ship sinks and a stand-in hangs still: without this the one on the deck logs out two blocks above it.
                org.joml.Vector3dc pose = found.logicalPose().position();
                server.getPlayerList().getPlayer(STANDING).moveTo(pose.x() - 2.5, pose.y() + 0.4, pose.z() + 2.5);
                logOut();
                ShipCrossings.request(ShipTransfer.board(found), server.getLevel(MOON), HIGH_OVER_THE_MOON, ShipCrossings.Kind.MANUAL);
                next(Phase.SHIP_WENT_ON, 800);
            }
            case SHIP_WENT_ON -> {
                expect("the ship went on to the Moon without them", shipIn(server.getLevel(MOON)) != null);
                shipLevel = MOON;
                logIn();
                look("the moment they are back, the ship on the Moon", false);
                next(Phase.BACK_ON_THE_MOON, WATCH_TICKS);
            }
            case BACK_ON_THE_MOON -> {
                look("back, the ship on the Moon", true);
                ServerLevel moon = server.getLevel(MOON);
                ServerSubLevel left = shipIn(moon);
                logOut();
                ServerPlayer friend = server.getPlayerList().getPlayer(FRIEND);
                if (friend != null) {
                    server.getPlayerList().remove(friend);
                }
                if (left != null) {
                    SubLevelContainer.getContainer(moon).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
                }
                next(Phase.SHIP_GONE, 40);
            }
            case SHIP_GONE -> {
                logIn();
                next(Phase.BACK_AT_HOME, 130);
            }
            case BACK_AT_HOME -> {
                for (UUID id : WHO) {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    BlockPos.MutableBlockPos below = player.blockPosition().mutable();
                    while (below.getY() > player.level().getMinBuildHeight() && player.level().getBlockState(below).isAir()) {
                        below.move(0, -1, 0);
                    }
                    log("their ship is gone: " + player.level().dimension().location() + " " + player.position() + ", the next block below is "
                            + player.level().getBlockState(below) + " at " + below.getY());
                    expect("somebody whose ship is gone is at home, near the spawn", player.level() == server.overworld()
                            && player.blockPosition().distSqr(server.overworld().getSharedSpawnPos().atY(player.blockPosition().getY())) < 64 * 64);
                }
                clear(space);
                finish();
            }
        }
    }

    private static void next(Phase then, int ticks) {
        phase = then;
        wait = ticks;
    }

    private static void build(ServerLevel level) {
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                level.setBlock(ORIGIN.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(ORIGIN.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
        Block seat = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(SEAT_BLOCK));
        level.setBlock(SEAT, seat.defaultBlockState(), 3);
    }

    /** As the game itself makes a player who logs in: on the Overworld, whatever world they are saved in. */
    private static ServerPlayer join(UUID id, String name) {
        GameProfile profile = new GameProfile(id, name);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new StandInConnection(), player, CommonListenerCookie.createInitial(profile, false));
        player.setGameMode(GameType.CREATIVE);
        return player;
    }

    private static void logIn() {
        join(SEATED, "LoginSeated");
        join(STANDING, "LoginStanding");
    }

    private static void logOut() {
        java.util.Arrays.fill(firstSight, Double.NaN);
        for (UUID id : WHO) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                server.getPlayerList().remove(player);
            }
        }
    }

    private static void sitDown(ServerSubLevel found) {
        var plot = found.getPlot().getBoundingBox();
        ServerLevel level = found.getLevel();
        ServerPlayer pilot = server.getPlayerList().getPlayer(SEATED);
        for (BlockPos pos : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
            if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals(SEAT_BLOCK)) {
                pilot.gameMode.useItemOn(pilot, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos.immutable(), false));
                log("seat at " + pos.toShortString() + ", riding " + pilot.getVehicle());
                return;
            }
        }
        fail("the seat is not in the ship");
    }

    /** A stand-in has no client to be carried along by, so it is set on its spot while the ship is beside it. */
    private static void standOnDeck(ServerLevel level) {
        ServerPlayer standing = server.getPlayerList().getPlayer(STANDING);
        ServerSubLevel found = shipIn(level);
        if (standing != null && found != null && standing.level() == level) {
            Vec3 at = found.logicalPose().transformPosition(standingSpot);
            standing.moveTo(at.x, at.y, at.z);
        }
    }

    /** How far from the ship's middle each was on the first tick the ship was there too: afterwards the ship moves on and a stand-in does not. */
    private static void measureFirstSight(ServerLevel level) {
        ServerSubLevel found = shipIn(level);
        if (found == null) {
            return;
        }
        Vec3 middle = middle(found);
        for (int i = 0; i < WHO.length; i++) {
            ServerPlayer player = server.getPlayerList().getPlayer(WHO[i]);
            if (player != null && phase != Phase.SETTLE && phase != Phase.ASSEMBLE && phase != Phase.CROSS && phase != Phase.FOLLOW && Double.isNaN(firstSight[i])) {
                firstSight[i] = player.level() == level ? player.position().distanceTo(middle) : Double.POSITIVE_INFINITY;
            }
        }
    }

    private static Vec3 middle(ServerSubLevel found) {
        BoundingBox3dc box = found.boundingBox();
        return new Vec3((box.minX() + box.maxX()) / 2, box.maxY(), (box.minZ() + box.maxZ()) / 2);
    }

    private static void look(String when, boolean judge) {
        ServerSubLevel found = shipIn(server.getLevel(shipLevel));
        log("--- " + when + ": ship " + (found == null ? "not there" : "at " + middle(found)));
        for (int i = 0; i < WHO.length; i++) {
            UUID id = WHO[i];
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            String who = id.equals(SEATED) ? "the one in the seat" : "the one on the deck";
            if (player == null) {
                fail(who + " is not on the server");
                continue;
            }
            log(who + ": " + player.level().dimension().location() + " " + player.position() + ", riding " + player.getVehicle());
            if (judge) {
                expect(who + " is in the ship's world, " + when, player.level().dimension().equals(shipLevel));
                if (id.equals(SEATED)) {
                    Seat seat = Seating.of(player);
                    expect(who + " is seated, " + when, seat != null && BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(seat.block()).getBlock()).toString().equals(SEAT_BLOCK));
                }
                expect(who + " came out aboard, " + when + " (" + Math.round(firstSight[i] * 10) / 10.0 + " blocks from the ship's middle)", firstSight[i] < ABOARD);
            }
        }
    }

    /** A stand-in saved by an earlier run would start that run's way: in space. */
    private static void forgetStandIns() {
        Path players = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        try {
            for (UUID id : new UUID[] {SEATED, STANDING, FRIEND}) {
                Files.deleteIfExists(players.resolve(id + ".dat"));
                Files.deleteIfExists(players.resolve(id + ".dat_old"));
            }
        } catch (IOException e) {
            fail("could not clear the stand-ins' saved data: " + e);
        }
    }

    private static void clear(ServerLevel space) {
        logOut();
        forgetStandIns();
        ServerSubLevel left = shipIn(space);
        if (left != null) {
            SubLevelContainer.getContainer(space).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
        }
    }

    private static ServerSubLevel shipIn(ServerLevel level) {
        ServerSubLevelContainer ships = level == null || ship == null ? null : SubLevelContainer.getContainer(level);
        return ships != null && ships.getSubLevel(ship) instanceof ServerSubLevel found ? found : null;
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static void finish() {
        armed = false;
        log("RESULT: " + checks + " checks, " + failures + " failures");
        server.halt(false);
    }

    private static void expect(String what, boolean ok) {
        checks++;
        if (!ok) {
            failures++;
        }
        log((ok ? "PASS " : "FAIL ") + what);
    }

    private static void fail(String message) {
        expect(message, false);
    }

    private static void log(String message) {
        System.out.println("[login-checks] " + message);
    }
}
