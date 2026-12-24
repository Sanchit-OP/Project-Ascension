package com.ascension.compat.sable.internal;

import com.mojang.authlib.GameProfile;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * The Gravity Sensor aboard a ship that goes from Earth to space and on to the Moon, and what a turning ship does in space with and without
 * Aeroworks' Gyroscope. Dormant unless {@code gravity-checks.txt} is in the game directory. Reports with {@code [gravity-checks]}.
 */
public final class GravityChecks {

    private static final String TRIGGER = "gravity-checks.txt";
    private static final int SIDE = 9;
    private static final int Y = 200;
    private static final int SIGNAL = 10;
    private static final Vec3 OPEN_SPACE = new Vec3(900.0, 0.0, 700.0);
    private static final ResourceKey<Level> SPACE = world("ascension_worlds:space");
    private static final ResourceKey<Level> MOON = world("ascension_worlds:moon");
    private static final UUID WATCHER = UUID.nameUUIDFromBytes("OfflinePlayer:GravityWatcher".getBytes(StandardCharsets.UTF_8));

    private enum Phase { SETTLE, ON_THE_GROUND, ASSEMBLE, ABOARD, IN_SPACE, ON_THE_MOON, TURN_WITHOUT, KICKED_WITHOUT, PUSHED_WITHOUT, TURN_WITH, KICKED_WITH, PUSHED_WITH }

    private static MinecraftServer server;
    private static boolean armed;
    private static Phase phase = Phase.SETTLE;
    private static int wait = 100;
    private static int checks;
    private static int failures;
    private static UUID ship;

    private GravityChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        try {
            if (!Files.deleteIfExists(trigger)) {
                return;
            }
        } catch (IOException e) {
            return;
        }
        gameBus.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            armed = true;
        });
        gameBus.addListener((ServerTickEvent.Post event) -> {
            if (!armed) {
                return;
            }
            try {
                step();
            } catch (RuntimeException e) {
                expect("the checks threw " + e, false);
                e.printStackTrace();
                finish();
            }
        });
    }

    private static void step() {
        ServerLevel earth = server.overworld();
        ServerLevel space = server.getLevel(SPACE);
        ServerLevel moon = server.getLevel(MOON);
        watch(earth, space, moon);
        boolean pushed = phase == Phase.PUSHED_WITHOUT || phase == Phase.PUSHED_WITH;
        if (pushed) {
            // A thruster beside the balance point: the same turn added every tick, 0.3 rad/s each second.
            RigidBodyHandle.of(shipIn(space)).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(0.015, 0.0, 0.0));
        }
        if ((pushed || phase == Phase.KICKED_WITHOUT || phase == Phase.KICKED_WITH) && wait % 20 == 0) {
            turning(phase.name(), space);
        }
        if (--wait > 0) {
            return;
        }
        switch (phase) {
            case SETTLE -> {
                deck(earth, new BlockPos(0, Y, 0));
                plate(earth, new BlockPos(0, Y, 0));
                ServerPlayer watcher = new ServerPlayer(server, earth, new GameProfile(WATCHER, "GravityWatcher"), ClientInformation.createDefault());
                server.getPlayerList().placeNewPlayer(new StandInConnection(), watcher, CommonListenerCookie.createInitial(watcher.getGameProfile(), false));
                watcher.setGameMode(GameType.CREATIVE);
                watcher.getAbilities().flying = true;
                watcher.teleportTo(earth, 4.5, Y + 6, 4.5, 0.0F, 0.0F);
                next(Phase.ON_THE_GROUND, 40);
            }
            case ON_THE_GROUND -> {
                BlockPos sensor = new BlockPos(8, Y + 2, 1);
                gives("on the ground on Earth, showing the gravity", earth, sensor, 15);
                pass(earth, sensor, 0);
                next(Phase.ASSEMBLE, 10);
            }
            case ASSEMBLE -> {
                gives("on the ground on Earth, passing on " + SIGNAL, earth, new BlockPos(8, Y + 2, 1), SIGNAL);
                assemble(earth, new BlockPos(0, Y, 0));
                next(Phase.ABOARD, 30);
            }
            case ABOARD -> {
                take(earth);
                gives("aboard on Earth, passing on " + SIGNAL, earth, sensorOf(earth), SIGNAL);
                ShipCrossings.request(ShipTransfer.board(shipIn(earth)), space, OPEN_SPACE, ShipCrossings.Kind.MANUAL);
                next(Phase.IN_SPACE, 200);
            }
            case IN_SPACE -> {
                gives("aboard in space, passing on " + SIGNAL, space, sensorOf(space), 0);
                pass(space, sensorOf(space), 1);
                gives("aboard in space, never less than 1", space, sensorOf(space), 1);
                ShipCrossings.request(ShipTransfer.board(shipIn(space)), moon, new Vec3(300.0, 200.0, 300.0), ShipCrossings.Kind.MANUAL);
                next(Phase.ON_THE_MOON, 200);
            }
            case ON_THE_MOON -> {
                gives("aboard on the Moon, passing on " + SIGNAL, moon, sensorOf(moon), 2);
                remove(moon);
                turner(space, false);
                next(Phase.TURN_WITHOUT, 40);
            }
            case TURN_WITHOUT, TURN_WITH -> {
                take(space);
                RigidBodyHandle.of(shipIn(space)).addLinearAndAngularVelocity(new Vector3d(), new Vector3d(1.0, 0.5, 0.7));
                next(phase == Phase.TURN_WITH ? Phase.KICKED_WITH : Phase.KICKED_WITHOUT, 200);
            }
            case KICKED_WITHOUT -> next(Phase.PUSHED_WITHOUT, 200);
            case PUSHED_WITHOUT -> {
                remove(space);
                turner(space, true);
                next(Phase.TURN_WITH, 100);
            }
            case KICKED_WITH -> next(Phase.PUSHED_WITH, 200);
            case PUSHED_WITH -> {
                remove(space);
                finish();
            }
        }
    }

    /** Somebody has to be near, or the ship is put away. */
    private static void watch(ServerLevel... levels) {
        ServerPlayer watcher = server.getPlayerList().getPlayer(WATCHER);
        for (ServerLevel level : levels) {
            ServerSubLevel found = shipIn(level);
            if (watcher != null && found != null) {
                Vector3d at = new Vector3d(found.logicalPose().position());
                if (watcher.level() != level) {
                    watcher.teleportTo(level, at.x, at.y + 12.0, at.z, 0.0F, 0.0F);
                } else {
                    watcher.moveTo(at.x, at.y + 12.0, at.z);
                }
            }
        }
    }

    private static void deck(ServerLevel level, BlockPos corner) {
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                level.setBlock(corner.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(corner.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
    }

    /** A redstone block, six pieces of dust (15 down to 10), and the plate with its back to the last. */
    private static void plate(ServerLevel level, BlockPos corner) {
        level.setBlock(corner.offset(1, 2, 1), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        for (int x = 2; x <= 7; x++) {
            level.setBlock(corner.offset(x, 2, 1), Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
        }
        level.setBlock(corner.offset(8, 2, 1), SableContent.GRAVITY_SENSOR.get().defaultBlockState().setValue(GravitySensorBlock.FACING, Direction.WEST), 3);
    }

    /** A bare ship in open space, with a Gyroscope turned as fast as Create turns, or without. */
    private static void turner(ServerLevel space, boolean gyroscope) {
        BlockPos corner = BlockPos.containing(OPEN_SPACE).offset(0, 100, 0);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                space.setChunkForced((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z, true);
            }
        }
        deck(space, corner);
        if (gyroscope) {
            run(space, "setblock " + at(corner.offset(4, 1, 4)) + " create:creative_motor[facing=up]{ScrollValue:256}");
            run(space, "setblock " + at(corner.offset(4, 2, 4)) + " aeroworks:gyroscope[facing=down]");
        }
        assemble(space, corner);
    }

    private static void turning(String when, ServerLevel level) {
        ServerSubLevel found = shipIn(level);
        if (found == null) {
            log(when + ": no ship");
            return;
        }
        double speed = Math.toDegrees(RigidBodyHandle.of(found).getAngularVelocity(new Vector3d()).length());
        double tilt = Math.toDegrees(found.logicalPose().orientation().transform(new Vector3d(0.0, 1.0, 0.0)).angle(new Vector3d(0.0, 1.0, 0.0)));
        log(String.format("%s, %d s left: turns %.0f degrees a second, tilted %.0f", when, wait / 20, speed, tilt));
    }

    private static void assemble(ServerLevel level, BlockPos corner) {
        run(level, "sable assemble area " + at(corner) + " " + at(corner.offset(SIDE - 1, 2, SIDE - 1)));
    }

    private static void run(ServerLevel level, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level), command);
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void take(ServerLevel level) {
        ship = SubLevelContainer.getContainer(level).getAllSubLevels().getFirst().getUniqueId();
    }

    private static void remove(ServerLevel level) {
        ServerSubLevel left = shipIn(level);
        if (left != null) {
            SubLevelContainer.getContainer(level).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
        }
        ship = null;
    }

    private static ServerSubLevel shipIn(ServerLevel level) {
        ServerSubLevelContainer ships = level == null || ship == null ? null : SubLevelContainer.getContainer(level);
        return ships != null && ships.getSubLevel(ship) instanceof ServerSubLevel found ? found : null;
    }

    private static BlockPos sensorOf(ServerLevel level) {
        ServerSubLevel found = shipIn(level);
        if (found == null) {
            return null;
        }
        var plot = found.getPlot().getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
            if (level.getBlockState(pos).is(SableContent.GRAVITY_SENSOR.get())) {
                return pos.immutable();
            }
        }
        return null;
    }

    /** What two clicks by hand do: the mode, and the least it passes on. */
    private static void pass(ServerLevel level, BlockPos pos, int floor) {
        BlockState state = level.getBlockState(pos).setValue(GravitySensorBlock.MODE, GravitySensorBlock.Mode.SCALE);
        level.setBlock(pos, state, 2);
        ((GravitySensorBlockEntity) level.getBlockEntity(pos)).setFloor(floor);
        ((GravitySensorBlock) state.getBlock()).refresh(level, pos, state);
    }

    private static void gives(String when, ServerLevel level, BlockPos pos, int wanted) {
        if (pos == null) {
            expect("the plate " + when + ": there is no plate", false);
            return;
        }
        BlockState state = level.getBlockState(pos);
        int output = state.is(SableContent.GRAVITY_SENSOR.get()) ? state.getSignal(level, pos, state.getValue(GravitySensorBlock.FACING)) : -1;
        expect("the plate " + when + " gives " + output + ", wanted " + wanted + " (weight " + (output < 0 ? "?" : state.getValue(GravitySensorBlock.WEIGHT)) + ")",
                output == wanted);
    }

    private static ResourceKey<Level> world(String name) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(name));
    }

    private static void next(Phase following, int ticks) {
        phase = following;
        wait = ticks;
    }

    private static void finish() {
        armed = false;
        ServerPlayer watcher = server.getPlayerList().getPlayer(WATCHER);
        if (watcher != null) {
            server.getPlayerList().remove(watcher);
        }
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

    private static void log(String message) {
        System.out.println("[gravity-checks] " + message);
    }
}
