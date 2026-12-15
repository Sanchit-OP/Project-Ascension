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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A development aid, dormant unless a file named {@code crossing-checks.txt} sits in the game directory: on a dedicated server it
 * builds a 40 by 40 platform (three chunks wide) in the Overworld, makes it a Sable ship, puts a stand-in player on its deck,
 * and sends the ship, as a real crossing, into space over the Moon, where {@link ShipVoyages} then takes it down to the Moon by itself.
 * It asks the two things ADR-0035 and Sanchit's "ship first, then the player" (2026-12-15) promise: the ship is across before its
 * crew is moved, and the crew then comes out on the ship, at both crossings. Prints {@code PASS} or {@code FAIL} lines tagged
 * {@code [crossing-checks]} and stops the server. Run it in a throwaway world: it leaves a ledger file and a player file behind.
 */
public final class CrossingChecks {

    private static final String TRIGGER = "crossing-checks.txt";
    private static final BlockPos ORIGIN = new BlockPos(0, 200, 0);
    private static final int SIDE = 40;
    private static final Vec3 OVER_THE_MOON = new Vec3(4050.0, 0.0, 0.0);
    private static final ResourceKey<Level> SPACE = dimension("ascension_worlds:space");
    private static final ResourceKey<Level> MOON = dimension("ascension_worlds:moon");
    private static final UUID STAND_IN = UUID.nameUUIDFromBytes("OfflinePlayer:CrossingChecks".getBytes(StandardCharsets.UTF_8));
    private static final int SETTLE_TICKS = 100;
    private static final int TIME_LIMIT_TICKS = 900;
    /** How far outside a ship's bounds the crew may come out and still be "on" it (the ship keeps moving as they arrive). */
    private static final double ON_DECK = 4.0;

    private static MinecraftServer server;
    private static boolean armed;
    private static int phase;
    private static int wait;
    private static int checks;
    private static int failures;

    private static UUID ship;
    private static Vec3 spot;
    private static long started;
    private static long shipInSpace = -1;
    private static long crewInSpace = -1;
    private static long shipOnMoon = -1;
    private static long crewOnMoon = -1;
    private static boolean crewMovedEarly;
    private static boolean crewOnDeckInSpace;
    private static boolean crewOnDeckOnMoon;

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
        for (int x = 0; x <= SIDE / 16; x++) {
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
    }

    private static void join(ServerLevel level) {
        GameProfile profile = new GameProfile(STAND_IN, "CrossingChecks");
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
        Vec3 deck = new Vec3((box.minX() + box.maxX()) / 2.0, box.maxY() + 0.8, (box.minZ() + box.maxZ()) / 2.0);
        spot = found.logicalPose().transformPositionInverse(deck);
        log("ship " + ship + " is " + Math.round(box.maxX() - box.minX()) + " blocks wide; the stand-in is on its deck");
        placeCrew(found);
        ServerLevel space = server.getLevel(SPACE);
        int chunks = ShipCrossings.request(ShipTransfer.board(found), space, OVER_THE_MOON, ShipCrossings.Kind.MANUAL);
        log("crossing asked for: " + chunks + " chunks to ready");
        started = server.getTickCount();
        phase = 3;
    }

    /** Sets the stand-in on the deck spot of {@code found}, wherever the ship has got to. */
    private static void placeCrew(ServerSubLevel found) {
        ServerPlayer player = server.getPlayerList().getPlayer(STAND_IN);
        if (player != null) {
            Vec3 at = found.logicalPose().transformPosition(spot);
            player.moveTo(at.x, at.y, at.z);
        }
    }

    private static void observe(ServerLevel overworld) {
        long now = server.getTickCount();
        ServerPlayer player = server.getPlayerList().getPlayer(STAND_IN);
        ServerLevel space = server.getLevel(SPACE);
        ServerLevel moon = server.getLevel(MOON);
        if (player == null) {
            fail("the stand-in player is gone");
            finish();
            return;
        }
        // The stand-in has no client to be carried along by Sable, so it is set on the deck every tick that the ship is in its level.
        ServerSubLevel alongside = shipIn(player.serverLevel());
        if (alongside != null) {
            placeCrew(alongside);
        }
        ServerSubLevel inSpace = shipIn(space);
        ServerSubLevel onMoon = shipIn(moon);
        if (shipInSpace < 0 && inSpace != null) {
            shipInSpace = now;
        }
        if (shipOnMoon < 0 && onMoon != null) {
            shipOnMoon = now;
        }
        ResourceKey<Level> where = player.level().dimension();
        if (crewInSpace < 0 && where.equals(SPACE)) {
            crewInSpace = now;
            crewMovedEarly |= inSpace == null;
            crewOnDeckInSpace = inSpace != null && onDeck(inSpace, player.position());
        }
        if (crewOnMoon < 0 && where.equals(MOON)) {
            crewOnMoon = now;
            crewMovedEarly |= onMoon == null;
            crewOnDeckOnMoon = onMoon != null && onDeck(onMoon, player.position());
        }
        if ((crewOnMoon >= 0 && now - crewOnMoon > 40) || now - started > TIME_LIMIT_TICKS) {
            conclude(player, space, now);
        }
    }

    private static void conclude(ServerPlayer player, ServerLevel space, long now) {
        int hold = CrewFollow.CONFIRM_TICKS - 2;
        expect("the ship crossed into space (tick " + shipInSpace + ")", shipInSpace >= 0);
        expect("the crew followed it into space (tick " + crewInSpace + ")", crewInSpace >= 0);
        expect("the crew was never moved before its ship was across", !crewMovedEarly);
        expect("the crew came after the ship had held in space (" + (crewInSpace - shipInSpace) + " ticks later)",
                shipInSpace >= 0 && crewInSpace - shipInSpace >= hold && crewInSpace - shipInSpace <= CrewFollow.GIVE_UP_TICKS);
        expect("the crew came out on the deck in space", crewOnDeckInSpace);
        expect("the ship went on to the Moon by itself (tick " + shipOnMoon + ")", shipOnMoon >= 0);
        expect("the crew followed it to the Moon (tick " + crewOnMoon + ")", crewOnMoon >= 0);
        expect("the crew came after the ship had held on the Moon (" + (crewOnMoon - shipOnMoon) + " ticks later)",
                shipOnMoon >= 0 && crewOnMoon - shipOnMoon >= hold && crewOnMoon - shipOnMoon <= CrewFollow.GIVE_UP_TICKS);
        expect("the crew came out on the deck on the Moon", crewOnDeckOnMoon);
        expect("the ship is no longer in space", shipIn(space) == null);
        expect("the stand-in is alive and on the Moon", player.isAlive() && player.level().dimension().equals(MOON));
        expect("nothing is left waiting or following", ship != null && !ShipCrossings.isPending(ship));
        // Leave the world as found.
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevel left = shipIn(level);
            if (left != null) {
                SubLevelContainer.getContainer(level).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
            }
        }
        server.getPlayerList().remove(player);
        forceChunks(server.overworld(), false);
        log("finished after " + (now - started) + " ticks");
        finish();
    }

    private static boolean onDeck(ServerSubLevel found, Vec3 at) {
        BoundingBox3dc b = found.boundingBox();
        return at.x >= b.minX() - ON_DECK && at.x <= b.maxX() + ON_DECK
                && at.y >= b.minY() - ON_DECK && at.y <= b.maxY() + ON_DECK
                && at.z >= b.minZ() - ON_DECK && at.z <= b.maxZ() + ON_DECK;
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
