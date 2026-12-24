package com.ascension.compat.sable.internal;

import com.ascension.compat.sable.internal.client.dev.ShipProbe;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A development aid, dormant unless a file named {@code flight-checks.txt} sits in the game directory: it flies the starter ship
 * (docs/progression/starter-spaceship.md) on a dedicated server. It reads the ship from the same schematic file the book hands a
 * player ({@code schematic=}), sets it on a stone pad in the Overworld, fills each liquid thruster's tank, makes it a ship the way
 * a player does (the Physics Assembler's own method, then Sable's {@code assemble area} if the assembler makes nothing), sets the
 * throttle with right-clicks on the analog levers, and flies it, a stand-in pilot kept on the deck. It prints one {@code [flight-checks]}
 * line a second (height, climb, tilt, fuel left) and the numbers that answer journey.md section 5.1: how heavy, how fast it rises, how
 * long its tanks last, and whether it reaches the line where Sable carries it to space.
 *
 * <p>The file's lines are {@code key=value}: {@code schematic} (the path of the .nbt, required), {@code origin} ("0,200,0", the ship's
 * lowest corner), {@code fuel} (a fluid id, default petrochem:kerosene), {@code fill} (mB a tank is given, default 1000),
 * {@code throttle} and {@code main} (the two analog levers' levels, 0 to 15, default 15 and 0), {@code seconds} (how long it flies,
 * default 150). Run it on a throwaway world: it leaves a ledger file and player files. The stand-in pilot has no client: what a
 * real one sees and feels is not covered.
 *
 * <p><b>The whole trip</b> ({@code trip=true}): Earth, space, the Moon and back, with a landing on both ({@link FlightTrip}); {@code throttle} is the
 * lever it climbs with. With {@code careless=true} the pilot leaves the lift on all the way to the Moon, to see what that does, and the flight ends
 * there; with {@code thrifty=true} it flies as a player with buckets has to: no waiting, no hover, the main engines run dry, and on the Moon only whole
 * buckets into empty tanks; {@code floor} (0 to 3) sets the ship's gravity sensors to another floor than the schematic's.
 *
 * <p><b>Lab mode</b> ({@code lab=true} in the file): the same site, fuel and assembly, then the server is left running instead of
 * flying the ship and stopping. Someone who joins can fly it; and an operator (or RCON) gets {@code /ascension lab status},
 * {@code /ascension lab lever <0 lift | 1 main engines> <0-15>} (the stand-in pilot's right-clicks until the lever reads that),
 * {@code /ascension lab jet <0 | 1>} (the nose jets' levers, on or off), {@code /ascension lab sit} (whoever asks, in the pilot's seat),
 * {@code /ascension lab pace <sable | held>} (the clock ships are drawn by, ADR-0041),
 * {@code /ascension lab puffs <server | client>} (who makes the flames and smoke, ADR-0039) and
 * {@code /ascension lab fuel <mB>} (each tank emptied and filled to that). In a client, {@code ShipProbe} also logs how smoothly it flies. The command is registered only in lab mode, so no
 * ordinary game has it.
 */
public final class FlightChecks {

    private static final String TRIGGER = "flight-checks.txt";
    private static final String FUEL_DEFAULT = "petrochem:kerosene";
    private static final int SETTLE_TICKS = 100;

    private static final Map<String, String> settings = new HashMap<>();

    private static MinecraftServer server;
    private static boolean armed;
    private static int phase;
    private static int wait;
    private static int checks;
    private static int failures;

    private static BlockPos origin;
    private static StructureTemplate template;
    private static BlockPos size;
    private static int blocksPlaced;
    private static String assembledBy = "nothing";
    private static UUID ship;
    private static UUID pilotId;
    private static Vec3 pilotSpot;
    private static final List<BlockPos> thrusters = new ArrayList<>();
    private static final List<BlockPos> analogLevers = new ArrayList<>();
    private static final List<BlockPos> jetLevers = new ArrayList<>();
    private static BlockPos pilotSeat;
    private static BlockPos gyroscope;
    private static BlockPos engine;
    private static int fuelAtStart;
    private static int fuelUsedLast;
    private static long leversDone = -1;
    private static long flightStart = -1;
    private static long endTick;
    private static double startY;
    private static double maxY;
    private static double maxClimb;
    private static double maxTilt;
    private static double maxSpeed;
    private static long fuelOutAt = -1;
    private static long firstLiftAt = -1;
    private static boolean wentToSpace;
    private static int liftPulls;
    private static int assembledByAttempts;
    private static int mainPulls;

    private FlightChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(trigger, StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq > 0 && !line.startsWith("#")) {
                    settings.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
                }
            }
            Files.deleteIfExists(trigger);
        } catch (IOException e) {
            return;
        }
        if ("true".equals(settings.get("lab"))) {
            gameBus.addListener(FlightChecks::registerLab);
            if (FMLEnvironment.dist == Dist.CLIENT) {
                ShipProbe.register();
            }
        }
        gameBus.addListener((ServerStartedEvent event) -> {
            server = event.getServer();
            armed = true;
            wait = SETTLE_TICKS;
        });
        gameBus.addListener(FlightChecks::onTick);
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (!armed) {
            return;
        }
        try {
            step();
        } catch (RuntimeException | ReflectiveOperationException | IOException e) {
            fail("the checks threw " + e);
            e.printStackTrace();
            finish();
        }
    }

    private static int intSetting(String key, int fallback) {
        String value = settings.get(key);
        return value == null ? fallback : Integer.parseInt(value);
    }

    private static void step() throws IOException, ReflectiveOperationException {
        ServerLevel overworld = server.overworld();
        switch (phase) {
            case 0 -> {
                if (--wait > 0) {
                    return;
                }
                setUp(overworld);
                phase = 1;
                wait = 40;
            }
            case 1 -> {
                if (--wait > 0) {
                    return;
                }
                assemble(overworld);
                phase = 2;
                wait = 60;
            }
            case 2 -> waitForShip(overworld);
            case 3 -> {
                follow();
                if (--wait > 0) {
                    return;
                }
                if ("true".equals(settings.get("trip"))) {
                    phase = 7;
                    FlightTrip.start(locate(), intSetting("throttle", 9), "true".equals(settings.get("careless")), "true".equals(settings.get("thrifty")), intSetting("floor", -1));
                } else {
                    startFlight();
                }
            }
            case 4 -> pullLevers();
            case 5 -> fly();
            case 7 -> FlightTrip.step();
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------------------------------ the site

    private static void setUp(ServerLevel level) throws IOException {
        String file = settings.get("schematic");
        if (file == null) {
            fail("flight-checks.txt names no schematic=");
            finish();
            return;
        }
        String[] o = settings.getOrDefault("origin", "0,200,0").split(",");
        origin = new BlockPos(Integer.parseInt(o[0].trim()), Integer.parseInt(o[1].trim()), Integer.parseInt(o[2].trim()));
        CompoundTag tag = NbtIo.readCompressed(Path.of(file), NbtAccounter.unlimitedHeap());
        template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), tag);
        size = new BlockPos(template.getSize().getX(), template.getSize().getY(), template.getSize().getZ());
        log("schematic " + file + ": " + size.getX() + " x " + size.getY() + " x " + size.getZ());

        // A pad of stone under the ship, with air in the box above it, and the chunks held for the whole check.
        int margin = 10;
        int x0 = origin.getX() - margin;
        int x1 = origin.getX() + size.getX() + margin;
        int z0 = origin.getZ() - margin;
        int z1 = origin.getZ() + size.getZ() + margin;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                level.setBlock(new BlockPos(x, origin.getY() - 2, z), Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x, origin.getY() - 1, z), Blocks.STONE.defaultBlockState(), 2);
                for (int y = origin.getY(); y < origin.getY() + size.getY() + 8; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS);

        net.minecraft.world.phys.AABB around = new net.minecraft.world.phys.AABB(origin).inflate(30);
        int glues = 0;
        for (net.minecraft.world.entity.Entity entity : level.getEntities((net.minecraft.world.entity.Entity) null, around, e -> true)) {
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            if (type.equals("create:super_glue")) {
                glues++;
                log("glue at " + entity.position() + " covers " + entity.getBoundingBox());
            }
        }
        log(glues + " super glue entities came with the schematic");
        // Fuel: the tank of every liquid thruster, as a bucket would fill it.
        Fluid fuel = BuiltInRegistries.FLUID.get(ResourceLocation.parse(settings.getOrDefault("fuel", FUEL_DEFAULT)));
        int fill = intSetting("fill", 1000);
        if (fuel == Fluids.EMPTY) {
            fail("no fluid named " + settings.getOrDefault("fuel", FUEL_DEFAULT));
            finish();
            return;
        }
        int found = 0;
        int filled = 0;
        Map<String, Integer> byId = new java.util.TreeMap<>();
        for (BlockPos pos : box(origin, size)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                blocksPlaced++;
                byId.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, Integer::sum);
            }
            if (isBlock(state, "simulated:red_portable_engine")) {
                fuelEngine(level.getBlockEntity(pos));
            }
            if (isBlock(state, "createpropulsion:thruster")) {
                found++;
                IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
                if (tank != null) {
                    filled += tank.fill(new FluidStack(fuel, fill), IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
        log("standing after placing: " + byId);
        log(blocksPlaced + " blocks placed, " + found + " liquid thrusters, " + filled + " mB of " + settings.getOrDefault("fuel", FUEL_DEFAULT) + " in their tanks");
        expect("the ship has 17 liquid thrusters", found == 17);
        expect("every thruster took " + fill + " mB", filled == found * fill);

        // The stand-in pilot, off to one side until the ship is assembled.
        pilotId = UUID.nameUUIDFromBytes("OfflinePlayer:FlightChecks".getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(pilotId, "FlightChecks");
        ServerPlayer pilot = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new StandInConnection(), pilot, CommonListenerCookie.createInitial(profile, false));
        pilot.setGameMode(GameType.SURVIVAL);
        pilot.setInvulnerable(true);
        pilot.moveTo(origin.getX() - 4.5, origin.getY() + 0.0, origin.getZ() + 9.5);
        pilotSpot = new Vec3(origin.getX() + 10.5, origin.getY() + 9.0, origin.getZ() + 9.5);
    }

    /** Coal in the Portable Engine's one fuel slot, as a player would put it in, so the gyroscope it turns has something to turn it. */
    private static void fuelEngine(BlockEntity entity) {
        try {
            Object inventory = entity.getClass().getField("inventory").get(entity);
            ((net.minecraft.world.Container) inventory).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL, 64));
            entity.setChanged();
            log("the portable engine holds 64 coal");
        } catch (ReflectiveOperationException e) {
            log("could not fuel the portable engine: " + e);
        }
    }

    /** A kinetic block's speed in rpm (Create's {@code getSpeed()}), by reflection since this jar has no Create on its classpath. */
    private static String rpm(ServerLevel level, BlockPos pos) {
        BlockEntity entity = pos == null ? null : level.getBlockEntity(pos);
        if (entity == null) {
            return "none";
        }
        try {
            return String.valueOf(Math.round((float) entity.getClass().getMethod("getSpeed").invoke(entity)));
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }

    private static Iterable<BlockPos> box(BlockPos from, BlockPos by) {
        return BlockPos.betweenClosed(from, from.offset(by.getX() - 1, by.getY() - 1, by.getZ() - 1));
    }

    static boolean isBlock(BlockState state, String id) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(id);
    }

    // ------------------------------------------------------------------------------------------ making it a ship

    /** The way a player does it: the Physics Assembler's lever. If that makes nothing, Sable's own area command does, and the report says so. */
    private static void assemble(ServerLevel level) throws ReflectiveOperationException {
        BlockPos assembler = null;
        for (BlockPos pos : box(origin, size)) {
            if (isBlock(level.getBlockState(pos), "simulated:physics_assembler")) {
                assembler = pos.immutable();
            }
        }
        if (assembler == null) {
            log("no physics assembler in the schematic");
        } else {
            BlockEntity entity = level.getBlockEntity(assembler);
            Method pull = entity.getClass().getMethod("assembleOrDisassemble");
            pull.invoke(entity);
            log("the physics assembler's lever pulled at " + assembler.toShortString());
        }
    }

    private static void waitForShip(ServerLevel level) {
        ServerSubLevel found = anyShip(level);
        if (found == null && --wait > 0) {
            return;
        }
        if (found == null) {
            log("the Physics Assembler made no ship from the schematic as placed (no glue in it); using Sable's assemble area instead");
            BlockPos far = origin.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level),
                    "sable assemble area " + origin.getX() + " " + origin.getY() + " " + origin.getZ() + " " + far.getX() + " " + far.getY() + " " + far.getZ());
            assembledBy = "sable assemble area";
            phase = 2;
            wait = 40;
            if (assembledByAttempts++ > 0) {
                fail("not even Sable's assemble area made a ship");
                finish();
            }
            return;
        }
        if (assembledBy.equals("nothing")) {
            assembledBy = "the Physics Assembler";
        }
        ship = found.getUniqueId();
        BoundingBox3dc box = found.boundingBox();
        int blocks = scanPlot(found);
        log("ship " + ship + " made by " + assembledBy + ": " + blocks + " blocks (" + blocksPlaced + " placed), "
                + Math.round(box.maxX() - box.minX()) + " x " + Math.round(box.maxY() - box.minY()) + " x " + Math.round(box.maxZ() - box.minZ())
                + " in the world, mass " + Math.round(found.getMassTracker().getMass()) + ", " + thrusters.size() + " thrusters, " + analogLevers.size() + " analog levers");
        Map<String, Integer> left = new java.util.TreeMap<>();
        for (BlockPos pos : box(origin, size)) {
            BlockState state = server.overworld().getBlockState(pos);
            if (!state.isAir()) {
                left.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, Integer::sum);
            }
        }
        log("left standing where the ship was built: " + left);
        expect("the whole ship, and only it, became a ship (" + blocks + " blocks, " + blocksPlaced + " placed)", blocks == blocksPlaced);
        expect("17 thrusters came with it", thrusters.size() == 17);
        fuelAtStart = fuelLeft(found);
        expect("their tanks came with them (" + fuelAtStart + " mB)", fuelAtStart > 0);
        pilotSpot = found.logicalPose().transformPositionInverse(new Vec3(pilotSpot.x, pilotSpot.y, pilotSpot.z));
        if (lab()) {
            phase = 6;
            log("LAB READY: the ship stands at " + origin.toShortString() + " in the Overworld, fuelled, with the server left running ("
                    + checks + " checks, " + failures + " failures so far); /ascension lab status | lever <0 lift, 1 main> <0-15> | fuel <mB>");
            return;
        }
        phase = 3;
        wait = 60;
    }

    /** Lists the ship's thrusters, analog levers (the nearer the nose first), gyroscope and engine from its storage, and counts its blocks. */
    static int scanPlot(ServerSubLevel found) {
        thrusters.clear();
        analogLevers.clear();
        jetLevers.clear();
        pilotSeat = null;
        gyroscope = null;
        engine = null;
        BoundingBox3ic plot = found.getPlot().getBoundingBox();
        int blocks = 0;
        for (int x = plot.minX(); x <= plot.maxX(); x++) {
            for (int y = plot.minY(); y <= plot.maxY(); y++) {
                for (int z = plot.minZ(); z <= plot.maxZ(); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = found.getLevel().getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    blocks++;
                    if (isBlock(state, "createpropulsion:thruster")) {
                        thrusters.add(pos);
                    } else if (isBlock(state, "create:analog_lever")) {
                        analogLevers.add(pos);
                    } else if (isBlock(state, "minecraft:lever")) {
                        jetLevers.add(pos);
                    } else if (isBlock(state, "create:white_seat")) {
                        pilotSeat = pilotSeat == null || pos.getX() > pilotSeat.getX() ? pos : pilotSeat;
                    } else if (isBlock(state, "aeroworks:gyroscope")) {
                        gyroscope = pos;
                    } else if (isBlock(state, "simulated:red_portable_engine")) {
                        engine = pos;
                    }
                }
            }
        }
        analogLevers.sort((a, b) -> Integer.compare(b.getX(), a.getX()));
        jetLevers.sort((a, b) -> Integer.compare(a.getZ(), b.getZ()));
        return blocks;
    }

    private static ServerSubLevel anyShip(ServerLevel level) {
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
        return ships == null ? null : ships.getAllSubLevels().stream().findFirst().orElse(null);
    }

    // ------------------------------------------------------------------------------------------ the lab

    private static boolean lab() {
        return "true".equals(settings.get("lab"));
    }

    private static void registerLab(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ascension")
                .then(Commands.literal("lab")
                        .requires(source -> source.hasPermission(4))
                        .then(Commands.literal("status").executes(context -> reply(context, labStatus())))
                        .then(Commands.literal("lever")
                                .then(Commands.argument("lever", IntegerArgumentType.integer(0, 1))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 15))
                                                .executes(context -> reply(context, labLever(IntegerArgumentType.getInteger(context, "lever"),
                                                        IntegerArgumentType.getInteger(context, "level")))))))
                        .then(Commands.literal("jet")
                                .then(Commands.argument("jet", IntegerArgumentType.integer(0, 1))
                                        .executes(context -> reply(context, labJet(IntegerArgumentType.getInteger(context, "jet"))))))
                        .then(Commands.literal("sit").executes(context -> reply(context, labSit(context.getSource().getPlayer()))))
                        .then(Commands.literal("puffs")
                                .then(Commands.literal("server").executes(context -> reply(context, labPuffs(false))))
                                .then(Commands.literal("client").executes(context -> reply(context, labPuffs(true)))))
                        .then(Commands.literal("pace")
                                .then(Commands.literal("sable").executes(context -> reply(context, labPace(false))))
                                .then(Commands.literal("held").executes(context -> reply(context, labPace(true)))))
                        .then(Commands.literal("fuel")
                                .then(Commands.argument("mB", IntegerArgumentType.integer(0, 10000))
                                        .executes(context -> reply(context, labFuel(IntegerArgumentType.getInteger(context, "mB"))))))));
    }

    /** The thrusters' puffs as Create Propulsion makes them, or as ADR-0039 does, to film one beside the other in one game. */
    private static String labPuffs(boolean onClient) {
        ThrusterPlumes.setOnClient(onClient);
        return "flames and smoke now come from the " + (onClient ? "client" : "server");
    }

    private static int reply(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int leverLevel(ServerLevel level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? -1 : entity.saveWithoutMetadata(level.registryAccess()).getInt("State");
    }

    static int lever(ServerLevel level, int which) {
        return leverLevel(level, analogLevers.get(which));
    }

    static ServerPlayer pilot() {
        return server.getPlayerList().getPlayer(pilotId);
    }

    static List<BlockPos> thrusters() {
        return thrusters;
    }

    static int blocksPlaced() {
        return blocksPlaced;
    }

    /** What the gyroscope tells whoever looks at it: how level the ship is, how much of it one can hold, and how many it would take. */
    static String gyroscopeShows(ServerSubLevel found) {
        BlockEntity entity = gyroscope == null ? null : found.getLevel().getBlockEntity(gyroscope);
        if (entity == null) {
            return "no gyroscope";
        }
        CompoundTag tag = entity.getUpdateTag(found.getLevel().registryAccess());
        return "level " + tag.getByte("StabilizedPercent") + " %, strength " + tag.getByte("CapacityPercent") + " %, " + tag.getInt("GyrosNeeded")
                + " needed for all of it, " + rpm(found.getLevel(), gyroscope) + " rpm";
    }

    /** Where the ship is, how it moves, what it holds, and what its levers read. */
    private static String labStatus() {
        ServerSubLevel found = locate();
        if (found == null) {
            return "no ship (" + (ship == null ? "none was made" : ship + " is not in any world") + ")";
        }
        ServerLevel level = found.getLevel();
        Vector3d velocity = found.latestLinearVelocity;
        Vector3d up = new Quaterniond(found.logicalPose().orientation()).transform(new Vector3d(0, 1, 0));
        org.joml.Vector3dc at = found.logicalPose().position();
        return String.format("ship %s in %s at x %.1f y %.1f z %.1f; climb %.2f b/s, speed %.2f b/s; tilt %.1f deg (up x %.2f z %.2f); mass %d; "
                        + "fuel %d mB in %d thrusters; lift lever %d, main-engine lever %d; engine %s rpm, gyroscope %s rpm; players on this server: %s",
                ship, level.dimension().location(), at.x(), at.y(), at.z(), velocity.y(), velocity.length(), tiltDegrees(found), up.x, up.z,
                Math.round(found.getMassTracker().getMass()), fuelLeft(found), thrusters.size(),
                analogLevers.size() > 0 ? leverLevel(level, analogLevers.get(0)) : -1, analogLevers.size() > 1 ? leverLevel(level, analogLevers.get(1)) : -1,
                rpm(level, engine), rpm(level, gyroscope), server.getPlayerList().getPlayers().stream().map(p -> p.getGameProfile().getName()).toList());
    }

    /** The stand-in pilot's right-clicks (shift to step down) until lever {@code which} reads {@code want}. */
    static String labLever(int which, int want) {
        ServerSubLevel found = locate();
        ServerPlayer pilot = pilotId == null ? null : server.getPlayerList().getPlayer(pilotId);
        if (found == null || pilot == null || analogLevers.size() <= which) {
            return "cannot: no ship, stand-in pilot or lever " + which;
        }
        BlockPos pos = analogLevers.get(which);
        ServerLevel level = found.getLevel();
        boolean wasSneaking = pilot.isShiftKeyDown();
        for (int i = 0; i < 40 && leverLevel(level, pos) != want; i++) {
            pilot.setShiftKeyDown(leverLevel(level, pos) > want);
            click(found, pilot, pos);
        }
        pilot.setShiftKeyDown(wasSneaking);
        return (which == 0 ? "lift" : "main engines") + " lever now reads " + leverLevel(level, pos);
    }

    /** Ships drawn by Sable's own clock, or by the one ADR-0041 holds back. */
    private static String labPace(boolean held) {
        ShipPace.setHeld(held);
        return "ships are drawn by " + (held ? "the held clock" : "Sable's own clock");
    }

    /** The stand-in pilot's right-click on a nose jet's lever: on, or off again. */
    private static String labJet(int which) {
        ServerSubLevel found = locate();
        ServerPlayer pilot = pilotId == null ? null : server.getPlayerList().getPlayer(pilotId);
        if (found == null || pilot == null || jetLevers.size() <= which) {
            return "cannot: no ship, stand-in pilot or jet " + which;
        }
        click(found, pilot, jetLevers.get(which));
        return "jet " + which + ": " + found.getLevel().getBlockState(jetLevers.get(which));
    }

    /** Whoever asks sits down in the pilot's seat, by a right-click on it. */
    private static String labSit(ServerPlayer player) {
        ServerSubLevel found = locate();
        if (found == null || player == null || pilotSeat == null) {
            return "cannot: no ship, player or seat";
        }
        player.gameMode.useItemOn(player, found.getLevel(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pilotSeat), Direction.UP, pilotSeat, false));
        return "in the seat at " + pilotSeat.toShortString() + ", riding " + player.getVehicle();
    }

    /** Each thruster's tank emptied and filled to {@code mB}. */
    static String labFuel(int mB) {
        ServerSubLevel found = locate();
        if (found == null) {
            return "no ship";
        }
        Fluid fuel = BuiltInRegistries.FLUID.get(ResourceLocation.parse(settings.getOrDefault("fuel", FUEL_DEFAULT)));
        for (BlockPos pos : thrusters) {
            IFluidHandler tank = found.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank != null) {
                tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                if (mB > 0) {
                    tank.fill(new FluidStack(fuel, mB), IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
        return "every tank now holds up to " + mB + " mB; " + fuelLeft(found) + " mB in all";
    }

    /**
     * Pours fuel into every tank until it is full, and says how much went into the main engines, the jets and the lift. With {@code buckets} only
     * where a whole one fits: a thruster refuses a bucket as long as its tank (1,000 mB) holds anything.
     */
    static String topUp(ServerSubLevel found, boolean buckets) {
        Fluid fuel = BuiltInRegistries.FLUID.get(ResourceLocation.parse(settings.getOrDefault("fuel", FUEL_DEFAULT)));
        int lift = 0;
        StringBuilder level = new StringBuilder();
        for (BlockPos pos : thrusters) {
            IFluidHandler tank = found.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank == null) {
                continue;
            }
            int before = tank.getFluidInTank(0).getAmount();
            int poured = buckets && tank.getTankCapacity(0) - before < 1000 ? 0 : tank.fill(new FluidStack(fuel, tank.getTankCapacity(0)), IFluidHandler.FluidAction.EXECUTE);
            if (found.getLevel().getBlockState(pos).getValue(BlockStateProperties.FACING).getAxis().isVertical()) {
                lift += poured;
            } else {
                level.append(String.format(" %d of %d left, %d poured;", before, tank.getTankCapacity(0), poured));
            }
        }
        return "main engines and jets:" + level + " into the lift thrusters " + lift + " mB";
    }

    // ------------------------------------------------------------------------------------------ flying

    /** Keeps the pilot on the deck wherever the ship has got to, as a real player's chunks would follow them. */
    static void follow() {
        ServerPlayer pilot = server.getPlayerList().getPlayer(pilotId);
        ServerSubLevel found = locate();
        if (pilot != null && found != null && pilot.level() == found.getLevel()) {
            Vec3 at = found.logicalPose().transformPosition(pilotSpot);
            pilot.moveTo(at.x, at.y, at.z);
        }
    }

    static ServerSubLevel locate() {
        if (ship == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
            if (ships != null && ships.getSubLevel(ship) instanceof ServerSubLevel found) {
                return found;
            }
        }
        if (lab()) {
            // Seen 2026-12-15: a ship Sable had parked and then loaded again (a player came near) had a new id. The lab has one ship, so take it.
            for (ServerLevel level : server.getAllLevels()) {
                ServerSubLevel again = anyShip(level);
                if (again != null) {
                    log("the ship is now " + again.getUniqueId() + " (it was " + ship + "); in " + level.dimension().location() + ", "
                            + scanPlot(again) + " blocks, " + thrusters.size() + " thrusters, " + analogLevers.size() + " analog levers");
                    ship = again.getUniqueId();
                    return again;
                }
            }
        }
        return null;
    }

    private static void startFlight() {
        ServerSubLevel found = locate();
        if (found == null) {
            fail("the ship is gone before it flew");
            finish();
            return;
        }
        startY = found.logicalPose().position().y();
        maxY = startY;
        log("on the pad at y " + round(startY) + ", " + fuelAtStart + " mB aboard; engine " + rpm(found.getLevel(), engine) + " rpm, gyroscope "
                + rpm(found.getLevel(), gyroscope) + " rpm; the pilot takes the levers");
        phase = 4;
        leversDone = 0;
    }

    /** One right-click a tick on each analog lever until it reads what was asked: the throttle (the first, forward) and the main engines (the second). */
    private static void pullLevers() {
        follow();
        ServerSubLevel found = locate();
        ServerPlayer pilot = server.getPlayerList().getPlayer(pilotId);
        int wantLift = intSetting("throttle", 15);
        int wantMain = intSetting("main", 0);
        boolean any = false;
        if (liftPulls < wantLift && analogLevers.size() > 0) {
            click(found, pilot, analogLevers.get(0));
            liftPulls++;
            any = true;
        }
        if (mainPulls < wantMain && analogLevers.size() > 1) {
            click(found, pilot, analogLevers.get(1));
            mainPulls++;
            any = true;
        }
        if (!any) {
            flightStart = server.getTickCount();
            endTick = flightStart + intSetting("seconds", 150) * 20L;
            log("throttle " + liftPulls + ", main engines " + mainPulls + ": flying");
            dump(locate());
            phase = 5;
        }
    }

    /** What the levers and thrusters hold, for when a ship will not fly. */
    private static void dump(ServerSubLevel found) {
        if (found == null) {
            return;
        }
        ServerLevel level = found.getLevel();
        for (BlockPos pos : analogLevers) {
            BlockEntity entity = level.getBlockEntity(pos);
            log("analog lever " + pos.toShortString() + ": " + level.getBlockState(pos) + " "
                    + (entity == null ? "no block entity" : entity.saveWithoutMetadata(level.registryAccess())));
        }
        int powered = 0;
        for (BlockPos pos : thrusters) {
            if (level.getBestNeighborSignal(pos) > 0) {
                powered++;
            }
        }
        log(powered + " of " + thrusters.size() + " thrusters have a redstone signal on them");
        if (!thrusters.isEmpty()) {
            BlockPos pos = thrusters.get(0);
            BlockEntity entity = level.getBlockEntity(pos);
            log("thruster " + pos.toShortString() + " " + level.getBlockState(pos) + " signal " + level.getBestNeighborSignal(pos) + " "
                    + (entity == null ? "no block entity" : entity.saveWithoutMetadata(level.registryAccess())));
        }
    }

    static void click(ServerSubLevel found, ServerPlayer pilot, BlockPos pos) {
        ServerLevel level = found.getLevel();
        BlockState state = level.getBlockState(pos);
        state.useWithoutItem(level, pilot, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void fly() {
        follow();
        long now = server.getTickCount();
        ServerSubLevel found = locate();
        if (found == null) {
            log("the ship is gone");
            conclude();
            return;
        }
        long t = now - flightStart;
        Vector3d velocity = found.latestLinearVelocity;
        double y = found.logicalPose().position().y();
        boolean inOverworld = found.getLevel() == server.overworld();
        if (inOverworld) {
            maxY = Math.max(maxY, y);
        } else {
            wentToSpace = true;
        }
        maxClimb = Math.max(maxClimb, velocity.y());
        maxSpeed = Math.max(maxSpeed, velocity.length());
        double tilt = tiltDegrees(found);
        maxTilt = Math.max(maxTilt, tilt);
        if (firstLiftAt < 0 && y > startY + 1.0) {
            firstLiftAt = t;
        }
        int fuel = fuelLeft(found);
        if (fuelOutAt < 0 && fuel == 0) {
            fuelOutAt = t;
        }
        if (t % 20 == 0) {
            String where = inOverworld ? "" : " in " + found.getLevel().dimension().location();
            Vector3d up = new Quaterniond(found.logicalPose().orientation()).transform(new Vector3d(0, 1, 0));
            log(String.format("t=%3ds y=%7.1f climb=%6.2f b/s speed=%6.2f tilt=%5.1f (up x %5.2f z %5.2f) gyro %s rpm fuel=%5d mB%s",
                    t / 20, y, velocity.y(), velocity.length(), tilt, up.x, up.z, rpm(found.getLevel(), gyroscope), fuel, where));
        }
        boolean landed = fuelOutAt >= 0 && t > fuelOutAt + 200 && velocity.length() < 0.2;
        if (now >= endTick || landed || (wentToSpace && t > 0 && !inOverworld && now > endTick - 1)) {
            conclude();
        }
    }

    static int fuelLeft(ServerSubLevel found) {
        int total = 0;
        for (BlockPos pos : thrusters) {
            IFluidHandler tank = found.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank != null) {
                total += tank.getFluidInTank(0).getAmount();
            }
        }
        return total;
    }

    static double tiltDegrees(ServerSubLevel found) {
        Vector3d up = new Quaterniond(found.logicalPose().orientation()).transform(new Vector3d(0, 1, 0));
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, up.y))));
    }

    private static void conclude() {
        ServerSubLevel found = locate();
        double mass = found == null ? Double.NaN : found.getMassTracker().getMass();
        log(String.format("most it climbed: %.1f blocks above the pad (apex y %.1f); fastest rise %.2f b/s; fastest %.2f b/s; worst tilt %.1f degrees",
                maxY - startY, maxY, maxClimb, maxSpeed, maxTilt));
        log("mass " + Math.round(mass) + "; tanks empty after " + (fuelOutAt < 0 ? "never (" + fuelLeftNow() + " mB left)" : round(fuelOutAt / 20.0) + " s")
                + "; first off the ground " + (firstLiftAt < 0 ? "never" : round(firstLiftAt / 20.0) + " s") + " after the levers; carried to space: " + wentToSpace);
        expect("it left the ground (rose " + round(maxY - startY) + " blocks)", maxY - startY >= 3.0);
        expect("it stayed level while it did (worst tilt " + round(maxTilt) + " degrees)", maxTilt < 30.0);
        finish();
    }

    private static int fuelLeftNow() {
        ServerSubLevel found = locate();
        return found == null ? 0 : fuelLeft(found);
    }

    private static double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    static void finish() {
        armed = false;
        log("RESULT: " + checks + " checks, " + failures + " failures");
        server.halt(false);
    }

    static void expect(String what, boolean ok) {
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

    static void log(String message) {
        System.out.println("[flight-checks] " + message);
    }
}
