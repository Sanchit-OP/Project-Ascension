package com.ascension.compat.sable.internal;

import com.ascension.compat.sable.internal.client.dev.SeatEyes;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Does everybody keep their seat when a ship changes worlds, <strong>with a real client</strong>? {@code CrossingChecks} asks the same of
 * stand-in players, who have no client to load a world and are not ticked as a player is.
 *
 * <p>Off unless {@code seat-checks.txt} is in the game folder, on the server and on each client ({@link SeatEyes}). Its lines, all optional:
 * {@code clients=1} (how many people to wait for), {@code standins=2}. It builds a small ship with a row of seats, a lever before each, and one
 * more seat on a turning Create bearing; sits everyone down (the last stand-in on the bearing), and takes it Earth to space, over the edge of the Moon (the crossing a ship makes by itself), off the Moon again past its
 * ceiling, and back to Earth. After each it asks every client what it sees, has it pull the lever by its seat, and prints {@code PASS} or
 * {@code FAIL} lines tagged {@code [seat-checks]}. At the end every client logs out and in again. Use a throwaway world.
 */
public final class SeatChecks {

    public static final String TRIGGER = "seat-checks.txt";
    public static final String TAG = "[seat-checks] ";
    private static final BlockPos ORIGIN = new BlockPos(0, 200, 0);
    private static final int SIDE = 12;
    private static final String SEAT = "create:white_seat";
    private static final ResourceKey<Level> SPACE = dimension("ascension_worlds:space");
    private static final ResourceKey<Level> MOON = dimension("ascension_worlds:moon");
    /** In space, forty blocks from the Moon's edge: far enough to be looked at, near enough to push the ship in. */
    private static final Vec3 BESIDE_THE_MOON = new Vec3(3760.0, 0.0, 0.0);
    private static final BlockPos BEARING = ORIGIN.offset(9, 3, 9);
    private static final int WATCH_TICKS = 240;
    private static final int LIMIT_TICKS = 1400;

    private enum Phase { PEOPLE, ASSEMBLE, SIT, SIT_TURNING, LEG, WATCH, PULLED, OUT, BACK, BACK_PULLED, DONE }

    private static final String[] LEGS = {"Earth to space", "space to the Moon", "the Moon to space", "space to Earth"};

    private static MinecraftServer server;
    private static Phase phase = Phase.PEOPLE;
    private static int wait;
    private static int leg = -1;
    private static int since;
    private static int clients = 1;
    private static int standIns = 2;
    private static int checks;
    private static int failures;
    private static UUID ship;
    /** Everyone aboard, the real people first, and the seat of each in the ship's own storage. */
    private static final List<UUID> crew = new ArrayList<>();
    private static final Map<UUID, Seat> seats = new HashMap<>();
    private static final Map<UUID, String> lastSeen = new HashMap<>();
    private static final Map<UUID, String> answers = new HashMap<>();
    private static final Map<UUID, Boolean> leverBefore = new HashMap<>();

    private SeatChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        Properties said = new Properties();
        try (var in = Files.newBufferedReader(trigger)) {
            said.load(in);
        } catch (IOException e) {
            return;
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            SeatEyes.register(gameBus, said);
            return;
        }
        trigger.toFile().delete();
        clients = Integer.parseInt(said.getProperty("clients", "1").trim());
        standIns = Integer.parseInt(said.getProperty("standins", "2").trim());
        gameBus.addListener((ServerStartedEvent event) -> server = event.getServer());
        gameBus.addListener(SeatChecks::onTick);
        gameBus.addListener(SeatChecks::onMount);
        gameBus.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(Commands.literal("seatcheck")
                .then(Commands.argument("said", StringArgumentType.greedyString()).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    answers.put(player.getUUID(), StringArgumentType.getString(context, "said"));
                    log("client " + player.getGameProfile().getName() + ": " + StringArgumentType.getString(context, "said"));
                    return 1;
                }))));
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (server == null || phase == Phase.DONE) {
            return;
        }
        try {
            note();
            step();
        } catch (RuntimeException e) {
            e.printStackTrace();
            expect("the checks threw " + e, false);
            finish();
        }
    }

    /** One line each time somebody's world, seat or life changes, so the log tells when it went wrong. */
    private static void note() {
        for (UUID id : crew) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            String now = player == null ? "not on the server" : player.level().dimension().location() + ", " + riding(player) + (player.isAlive() ? "" : ", dead")
                    + (player.isChangingDimension() ? ", its client has not answered yet" : "");
            if (!now.equals(lastSeen.put(id, now))) {
                log("tick " + server.getTickCount() + " " + name(id) + ": " + now);
            }
        }
    }

    private static String riding(Entity rider) {
        Entity vehicle = rider.getVehicle();
        return vehicle == null ? "riding nothing" : "riding " + BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()) + " #" + vehicle.getId() + " at "
                + vehicle.blockPosition().toShortString();
    }

    private static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntity() instanceof ServerPlayer player && crew.contains(player.getUUID())) {
            log("tick " + server.getTickCount() + " " + name(player.getUUID()) + " gets off, because of: " + StackWalker.getInstance().walk(frames -> frames
                    .skip(1).filter(f -> !f.getClassName().startsWith("net.neoforged.bus")).limit(9)
                    .map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName()).toList()));
        }
    }

    private static void step() {
        if (phase == Phase.PEOPLE) {
            List<ServerPlayer> here = server.getPlayerList().getPlayers();
            if (here.size() < clients || here.stream().anyMatch(ServerPlayer::isChangingDimension)) {
                wait = 200;
                return;
            }
        }
        if (phase == Phase.LEG) {
            fly();
            return;
        }
        if (phase == Phase.BACK && server.getPlayerList().getPlayers().size() < clients + standIns) {
            wait = WATCH_TICKS;
            if (++since > LIMIT_TICKS) {
                expect("everybody logged in again", false);
                finish();
            }
            return;
        }
        if (--wait > 0) {
            return;
        }
        ServerLevel overworld = server.overworld();
        switch (phase) {
            case PEOPLE -> {
                server.getPlayerList().getPlayers().forEach(player -> crew.add(player.getUUID()));
                for (int i = 0; i < standIns; i++) {
                    crew.add(standIn("SeatMate" + i));
                }
                build(overworld);
                for (UUID id : crew) {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    player.setGameMode(GameType.SURVIVAL);
                    player.setInvulnerable(true);
                    player.teleportTo(overworld, 2.5 + 2 * crew.indexOf(id), 203.0, 8.5, 180.0F, 20.0F);
                }
                next(Phase.ASSEMBLE, 100);
            }
            case ASSEMBLE -> {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(overworld),
                        "sable assemble area 0 200 0 " + (SIDE - 1) + " 204 " + (SIDE - 1));
                next(Phase.SIT, 40);
            }
            case SIT -> {
                ServerSubLevelContainer ships = SubLevelContainer.getContainer(overworld);
                ServerSubLevel found = ships == null ? null : ships.getAllSubLevels().stream().findFirst().orElse(null);
                if (found == null) {
                    expect("a ship was assembled", false);
                    finish();
                    return;
                }
                ship = found.getUniqueId();
                sitDown(found);
                next(Phase.SIT_TURNING, 40);
            }
            case SIT_TURNING -> {
                sitOnTheTurningPart(shipIn(overworld));
                next(Phase.WATCH, 60);
            }
            case WATCH -> {
                judge(leg < 0 ? "before the first crossing" : LEGS[leg]);
                next(Phase.PULLED, 20);
            }
            case PULLED -> {
                judgeLevers(leg < 0 ? "before the first crossing" : LEGS[leg]);
                if (++leg < LEGS.length) {
                    begin();
                } else {
                    logOut();
                }
            }
            case OUT -> {
                log("everybody is out; the stand-ins log in again");
                crew.subList(clients, crew.size()).forEach(id -> standIn("SeatMate" + (crew.indexOf(id) - clients)));
                since = 0;
                next(Phase.BACK, WATCH_TICKS);
            }
            case BACK -> {
                judge("after logging in again");
                next(Phase.BACK_PULLED, 20);
            }
            case BACK_PULLED -> {
                judgeLevers("after logging in again");
                finish();
            }
            default -> {
            }
        }
    }

    private static void next(Phase then, int ticks) {
        phase = then;
        wait = ticks;
        if (then == Phase.WATCH || then == Phase.BACK) {
            return;
        }
        since = 0;
    }

    private static void build(ServerLevel level) {
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                level.setBlock(ORIGIN.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(ORIGIN.offset(x, 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
        for (int i = 0; i < fixedSeats(); i++) {
            BlockPos seat = ORIGIN.offset(2 + 2 * i, 2, 4);
            level.setBlock(seat, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(SEAT)).defaultBlockState(), 3);
            level.setBlock(seat.north(2), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), 3);
        }
        level.setBlock(BEARING.below(), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(BEARING, facingUp("create:mechanical_bearing"), 3);
        level.setBlock(BEARING.above(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:red_seat")).defaultBlockState(), 3);
    }

    private static BlockState facingUp(String block) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(block)).defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
    }

    /** The last stand-in, if there are two, sits on a turning part instead of in a fixed seat. */
    private static int fixedSeats() {
        return standIns >= 2 ? crew.size() - 1 : crew.size();
    }

    private static void sitDown(ServerSubLevel found) {
        var plot = found.getPlot().getBoundingBox();
        ServerLevel level = found.getLevel();
        int i = 0;
        for (BlockPos pos : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
            String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
            if (block.equals("create:mechanical_bearing")) {
                // Power from below: the bearing takes the red seat on top of it and turns.
                level.setBlock(pos.below(), facingUp("create:creative_motor"), 3);
            }
            if (i < fixedSeats() && block.equals(SEAT)) {
                ServerPlayer player = server.getPlayerList().getPlayer(crew.get(i++));
                seats.put(player.getUUID(), new Seat(pos.immutable(), null));
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos.immutable(), false));
            }
        }
        expect("there is a fixed seat for " + fixedSeats() + " of the " + crew.size(), i == fixedSeats());
    }

    private static void sitOnTheTurningPart(ServerSubLevel found) {
        if (fixedSeats() == crew.size()) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(crew.getLast());
        var plot = found.getPlot().getBoundingBox();
        for (Entity each : found.getLevel().getAllEntities()) {
            if (BuiltInRegistries.ENTITY_TYPE.getKey(each.getType()).getPath().contains("contraption")) {
                seats.put(player.getUUID(), new Seat(BlockPos.ZERO, each.getUUID()));
                log("the turning part is " + each + ", its seats are " + CreateSeats.on(each));
            }
        }
        if (!seats.containsKey(player.getUUID())) {
            for (BlockPos pos : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
                String block = BuiltInRegistries.BLOCK.getKey(found.getLevel().getBlockState(pos).getBlock()).toString();
                if (found.getLevel().getBlockEntity(pos) != null || block.equals("create:red_seat")) {
                    log(pos.toShortString() + " " + found.getLevel().getBlockState(pos) + (found.getLevel().getBlockEntity(pos) == null ? "" : " "
                            + found.getLevel().getBlockEntity(pos).saveWithoutMetadata(server.registryAccess())));
                }
            }
        }
        boolean sits = seats.containsKey(player.getUUID()) && CreateSeats.sit(found.getLevel(), player, seats.get(player.getUUID()));
        expect("a stand-in sits down on a turning part", sits);
        if (!sits) {
            // Carry on with the others rather than wait for somebody who was never aboard.
            server.getPlayerList().remove(player);
            crew.removeLast();
            standIns--;
        }
    }

    /** Starts the next crossing, the way a ship makes it: the second and third are left to {@code ShipVoyages}, which sees the ship over its line. */
    private static void begin() {
        log("=== " + LEGS[leg]);
        since = 0;
        phase = Phase.LEG;
        ServerSubLevel found = shipIn(server.getLevel(from()));
        if (found == null) {
            expect("the ship is there to fly, " + LEGS[leg], false);
            finish();
            return;
        }
        switch (leg) {
            case 0 -> ShipCrossings.request(ShipTransfer.board(found), server.getLevel(SPACE), BESIDE_THE_MOON, ShipCrossings.Kind.MANUAL);
            case 3 -> ShipCrossings.request(ShipTransfer.board(found), server.overworld(), new Vec3(6.0, 290.0, 6.0), ShipCrossings.Kind.MANUAL);
            default -> {
            }
        }
    }

    private static void fly() {
        ServerSubLevel left = shipIn(server.getLevel(from()));
        if (left != null && leg == 1 && since % 10 == 0) {
            push(left, new Vector3d(12.0, 0.0, 0.0));
        } else if (left != null && leg == 2) {
            double line = server.getLevel(MOON).getMaxBuildHeight() + 3.0;
            if (left.logicalPose().position().y() < line - 2.0) {
                Vector3dc at = left.logicalPose().position();
                RigidBodyHandle.of(left).teleport(new Vector3d(at.x(), line, at.z()), left.logicalPose().orientation());
            }
            push(left, new Vector3d(0.0, 6.0, 0.0));
        }
        if (left != null && since == 0) {
            log("the ship is at " + left.logicalPose().position());
        }
        boolean across = shipIn(server.getLevel(to())) != null && crew.stream().allMatch(id -> server.getPlayerList().getPlayer(id) instanceof ServerPlayer player
                && player.level().dimension().equals(to()));
        if (across && !ShipCrossings.isPending(ship)) {
            log("tick " + server.getTickCount() + " everybody is across, " + since + " ticks after the start of this leg");
            next(Phase.WATCH, WATCH_TICKS);
        } else if (++since > LIMIT_TICKS) {
            expect("the ship and everybody aboard came across, " + LEGS[leg], false);
            finish();
        }
    }

    /** Brings the ship to that speed, whatever it was doing. */
    private static void push(ServerSubLevel found, Vector3d wanted) {
        RigidBodyHandle body = RigidBodyHandle.of(found);
        Vector3d more = new Vector3d(wanted).sub(body.getLinearVelocity());
        body.addLinearAndAngularVelocity(more, new Vector3d());
    }

    private static ResourceKey<Level> from() {
        return switch (leg) {
            case 0 -> Level.OVERWORLD;
            case 2 -> MOON;
            default -> SPACE;
        };
    }

    private static ResourceKey<Level> to() {
        return switch (leg) {
            case 1 -> MOON;
            case 3 -> Level.OVERWORLD;
            default -> SPACE;
        };
    }

    /** What the server knows, and a question to every client; their answers and the levers are read a second later. */
    private static void judge(String when) {
        answers.clear();
        for (UUID id : crew) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            expect("server: " + name(id) + " sits in their own seat, " + when, player != null && seats.containsKey(id) && seats.get(id).equals(CreateSeats.of(player)));
            if (player != null && crew.indexOf(id) < clients) {
                BlockPos seat = seats.get(id).block();
                BlockPos lever = seat.north(2);
                leverBefore.put(id, player.level().getBlockState(lever).getOptionalValue(LeverBlock.POWERED).orElse(false));
                player.sendSystemMessage(Component.literal(TAG + "look " + seat.getX() + " " + seat.getY() + " " + seat.getZ()));
            }
        }
    }

    private static void judgeLevers(String when) {
        for (UUID id : crew.subList(0, clients)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            String said = answers.getOrDefault(id, "no answer");
            expect("client of " + name(id) + ": sits in the seat, " + when, said.contains("seated=true"));
            expect("client of " + name(id) + ": sees all the others sitting, " + when, said.contains("others=" + (crew.size() - 1) + "/" + (crew.size() - 1)));
            expect("client of " + name(id) + ": is at the seat, on the ship, " + when, said.contains("near=true"));
            BlockPos lever = seats.get(id).block().north(2);
            expect(name(id) + " can pull the lever before their seat, " + when, player != null
                    && player.level().getBlockState(lever).getOptionalValue(LeverBlock.POWERED).orElse(false) != leverBefore.getOrDefault(id, false));
        }
    }

    private static void logOut() {
        log("=== logging out and in again");
        for (UUID id : crew) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && crew.indexOf(id) < clients) {
                player.sendSystemMessage(Component.literal(TAG + "reconnect"));
            } else if (player != null) {
                server.getPlayerList().remove(player);
            }
        }
        next(Phase.OUT, 40);
    }

    private static UUID standIn(String name) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new StandInConnection(), player, CommonListenerCookie.createInitial(profile, false));
        return player.getUUID();
    }

    private static ServerSubLevel shipIn(ServerLevel level) {
        ServerSubLevelContainer ships = level == null || ship == null ? null : SubLevelContainer.getContainer(level);
        return ships != null && ships.getSubLevel(ship) instanceof ServerSubLevel found ? found : null;
    }

    private static String name(UUID id) {
        int i = crew.indexOf(id);
        return i < clients ? "person " + (i + 1) : "stand-in " + (i - clients + 1) + (i >= fixedSeats() ? " (on the turning part)" : "");
    }

    private static ResourceKey<Level> dimension(String id) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(id));
    }

    private static void finish() {
        phase = Phase.DONE;
        log("RESULT: " + checks + " checks, " + failures + " failures");
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevel left = shipIn(level);
            if (left != null) {
                SubLevelContainer.getContainer(level).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
            }
        }
        server.getPlayerList().getPlayers().forEach(player -> player.sendSystemMessage(Component.literal(TAG + "bye")));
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
        System.out.println(TAG + message);
    }
}
