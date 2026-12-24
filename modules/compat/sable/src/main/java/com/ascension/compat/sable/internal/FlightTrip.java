package com.ascension.compat.sable.internal;

import com.ascension.worlds.api.SpaceTravel;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The whole trip of the starter ship, for {@link FlightChecks} ({@code trip=true}): up from Earth, a minute in space with the levers left as they
 * were, over to the Moon on the main engines, a hover there, a landing, up again, round on the nose jets, home and a landing on the pad.
 *
 * <p>The stand-in pilot only does what a person at the helm can: it sets the two analog levers and the two plain ones, and pours in fuel on the Moon.
 * Create's analog lever sends its new signal only {@link #LEVER_DELAY} ticks after the last click on it, so the pilot waits for that before it
 * touches the lift again: a hand that never rests steers with nothing (the first hover swung over 21 blocks that way). For each leg
 * the report says how long it took, how far the ship leaned, how fast it turned and what it burned.
 */
final class FlightTrip {

    private static final ResourceKey<Level> MOON = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("ascension_worlds:moon"));
    /** How strong one step of the lift lever is on Earth, and what the ship weighs there, for its mass of about 371: only the pilot's rule of thumb. */
    private static final double LIFT_PER_STEP = 1.32;
    private static final double EARTH_WEIGHT = 11.0;
    private static final double MOON_X = 4000.0;
    private static final double MOON_BODY = 192.0;
    private static final double EARTH_BODY = 384.0;
    /** The main engines go off this far before a planet: the ship coasts about 11 times its speed. */
    private static final double COAST = 500.0;
    private static final int LEVER_DELAY = 15;

    private enum Leg {
        EARTH_UP("up from Earth", 90), HANDS_OFF("a minute in space, hands off", 70), TO_THE_MOON("over to the Moon", 200), CARELESS("into the Moon's sky with the lift left on", 60), MOON_HOVER("hovering over the Moon", 100),
        MOON_DOWN("landing on the Moon", 180), MOON_STANDS("standing on the Moon", 12), MOON_UP_SAME("up from the Moon on Earth's lever", 120), MOON_UP("up from the Moon, full lever", 90),
        ROUND("turning round in space", 90), TO_EARTH("over to Earth", 200), EARTH_DOWN("landing on Earth", 180), EARTH_STANDS("standing on Earth", 12);

        private final String what;
        private final int patience;

        Leg(String what, int patienceSeconds) {
            this.what = what;
            this.patience = patienceSeconds * 20;
        }
    }

    private static final List<String> REPORT = new ArrayList<>();
    private static Leg leg;
    private static int ticks;
    private static int lost;
    private static int still;
    private static int leverMoves;
    private static int refills;
    private static double tiltSum;
    private static double tiltMost;
    private static double turnMost;
    private static double turnLast;
    private static double fallLast;
    private static double lowest;
    private static double highest;
    private static double startY;
    private static int startFuel;
    private static final List<BlockPos> jets = new ArrayList<>();
    private static final List<BlockPos> sensors = new ArrayList<>();
    private static int throttle;
    private static boolean careless;
    private static boolean thrifty;
    private static int floor;
    private static int liftSetAt;

    private FlightTrip() {
    }

    static void start(ServerSubLevel ship, int upLever, boolean leavesTheLiftOn, boolean savesFuel, int sensorFloor) {
        throttle = upLever;
        careless = leavesTheLiftOn;
        thrifty = savesFuel;
        var plot = ship.getPlot().getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(plot.minX(), plot.minY(), plot.minZ(), plot.maxX(), plot.maxY(), plot.maxZ())) {
            if (FlightChecks.isBlock(ship.getLevel().getBlockState(pos), "minecraft:lever")) {
                jets.add(pos.immutable());
            } else if (ship.getLevel().getBlockState(pos).is(SableContent.GRAVITY_SENSOR.get())) {
                sensors.add(pos.immutable());
            }
        }
        jets.sort(Comparator.comparingInt(BlockPos::getZ));
        FlightChecks.expect("two nose jet levers and two gravity sensors aboard", jets.size() == 2 && sensors.size() == 2);
        for (BlockPos pos : sensors) {
            if (ship.getLevel().getBlockEntity(pos) instanceof GravitySensorBlockEntity sensor) {
                if (sensorFloor >= 0) {
                    sensor.setFloor(sensorFloor);
                }
                floor = sensor.floor();
            }
        }
        FlightChecks.log("the gravity sensors' floor is " + floor + (careless ? ", and the pilot leaves the lift on" : ""));
        look(-90.0F);
        begin(Leg.EARTH_UP, ship);
        lift(throttle);
        gyroscope(ship);
    }

    static void step() {
        ServerSubLevel ship = FlightChecks.locate();
        ServerPlayer pilot = FlightChecks.pilot();
        if (ship == null || pilot == null || pilot.level() != ship.getLevel()) {
            if (++lost > 400) {
                FlightChecks.expect("ship and pilot are together, " + leg.what, false);
                end();
            }
            return;
        }
        lost = 0;
        ticks++;
        FlightChecks.follow();
        ServerLevel level = ship.getLevel();
        Vector3dc at = ship.logicalPose().position();
        Vector3d speed = ship.latestLinearVelocity;
        double tilt = FlightChecks.tiltDegrees(ship);
        turnLast = Math.toDegrees(RigidBodyHandle.of(ship).getAngularVelocity(new Vector3d()).length());
        tiltSum += tilt;
        tiltMost = Math.max(tiltMost, tilt);
        turnMost = Math.max(turnMost, turnLast);
        lowest = Math.min(lowest, at.y());
        highest = Math.max(highest, at.y());
        if (ticks % 60 == 0) {
            FlightChecks.log(String.format("%s, %d s: x %.0f y %.1f z %.0f, up %.2f, along %.2f, tilt %.1f, turns %.1f deg/s, lever %d, a lift thruster hears %d, fuel %d", leg.what, ticks / 20,
                    at.x(), at.y(), at.z(), speed.y(), Math.hypot(speed.x(), speed.z()), tilt, turnLast, FlightChecks.lever(level, 0), heard(ship), FlightChecks.fuelLeft(ship)));
        }
        if (!thrifty && ticks % 10 == 0 && level.dimension() != SpaceTravel.SPACE && leg != Leg.MOON_STANDS && leg != Leg.EARTH_STANDS && lowestTank(level) < 60) {
            refills++;
            FlightChecks.log("a lift tank is nearly empty: all filled again, " + leg.what);
            FlightChecks.labFuel(1000);
        }
        if (leg == Leg.TO_THE_MOON && level.dimension() == Level.OVERWORLD || leg == Leg.TO_EARTH && level.dimension() == MOON
                || (leg == Leg.MOON_HOVER || leg == Leg.MOON_DOWN) && level.dimension() == SpaceTravel.SPACE) {
            FlightChecks.expect("the ship is not carried to " + level.dimension().location() + " by surprise, " + leg.what, false);
            end();
            return;
        }
        if (ticks > leg.patience) {
            FlightChecks.expect("this leg ends in time: " + leg.what, false);
            end();
            return;
        }
        switch (leg) {
            case EARTH_UP -> {
                if (level.dimension() == SpaceTravel.SPACE) {
                    next(Leg.HANDS_OFF, ship);
                }
            }
            case HANDS_OFF -> {
                if (ticks == 100) {
                    FlightChecks.expect("in space a lift thruster hears " + heard(ship) + " of the lever's " + throttle, heard(ship) == floor);
                }
                if (ticks >= (careless || thrifty ? 200 : 1200)) {
                    FlightChecks.log(String.format("after %d s hands off: rose %.0f blocks, rises %.1f a second, drifted to x %.0f z %.0f", ticks / 20, at.y() - startY, speed.y(), at.x(), at.z()));
                    FlightChecks.expect("hands off in space the ship stays upright and does not spin", tiltMost < 10.0 && turnMost < 10.0);
                    next(Leg.TO_THE_MOON, ship);
                    lift(careless ? throttle : 0);
                }
            }
            case TO_THE_MOON -> {
                if (level.dimension() == MOON) {
                    FlightChecks.log(String.format("into the Moon's sky at y %.0f, up %.1f, along %.1f", at.y(), speed.y(), Math.hypot(speed.x(), speed.z())));
                    next(careless ? Leg.CARELESS : thrifty ? Leg.MOON_DOWN : Leg.MOON_HOVER, ship);
                    jet(ship, 0);
                    main(0);
                } else {
                    cruise(ship, MOON_X, MOON_BODY);
                }
            }
            case CARELESS -> {
                if (level.dimension() == SpaceTravel.SPACE || ticks >= 900) {
                    FlightChecks.log(level.dimension() == SpaceTravel.SPACE
                            ? String.format("back in space %.1f s after it came into the Moon's sky, the lever still at %d, the floor %d", ticks / 20.0, throttle, floor)
                            : String.format("still in the Moon's sky after %.0f s, at y %.0f, up %.1f", ticks / 20.0, at.y(), speed.y()));
                    end();
                }
            }
            case MOON_HOVER -> {
                climbAt(ship, 0.2, still == 0 ? 0.0 : Math.max(-1.0, Math.min(1.0, (startY - at.y()) * 0.15)));
                if (still == 0 && Math.abs(speed.y()) < 0.5 && Math.hypot(speed.x(), speed.z()) < 2.0) {
                    FlightChecks.log(String.format("still over the Moon after %.1f s, between y %.0f and %.0f", ticks / 20.0, lowest, highest));
                    still = ticks;
                    startY = lowest = highest = at.y();
                    leverMoves = 0;
                }
                if (still > 0 && ticks - still >= 600) {
                    FlightChecks.log(String.format("hovered for 30 s within %.1f blocks, the lever set %d times", highest - lowest, leverMoves));
                    FlightChecks.expect("the ship hovers over the Moon", highest - lowest < 8.0);
                    next(Leg.MOON_DOWN, ship);
                }
            }
            case MOON_DOWN, EARTH_DOWN -> {
                double clear = clearance(ship);
                climbAt(ship, leg == Leg.MOON_DOWN ? 0.2 : 1.0, -Math.max(1.0, Math.min(!thrifty ? 5.0 : leg == Leg.MOON_DOWN ? 7.0 : 10.0, clear * 0.15)));
                if (Math.abs(speed.y()) < 0.15 && clear < 6.0) {
                    if (++still > 20) {
                        lift(0);
                        FlightChecks.log(String.format("down, %.1f blocks over the ground, came down with %.1f, along %.1f, tilt %.1f", clear, fallLast, Math.hypot(speed.x(), speed.z()), tilt));
                        FlightChecks.expect("a soft landing, " + leg.what, fallLast < 4.0);
                        next(leg == Leg.MOON_DOWN ? Leg.MOON_STANDS : Leg.EARTH_STANDS, ship);
                    }
                } else {
                    still = 0;
                    fallLast = -speed.y();
                }
            }
            case MOON_STANDS, EARTH_STANDS -> {
                if (ticks >= 200) {
                    int blocks = FlightChecks.scanPlot(ship);
                    FlightChecks.expect(String.format("it stands: %d blocks, moved %.2f up or down, tilt %.1f, %s", blocks, highest - lowest, tilt, leg.what), blocks == FlightChecks.blocksPlaced() && tilt < 20.0);
                    if (leg == Leg.EARTH_STANDS) {
                        FlightChecks.log("home with " + lowestTank(level) + " mB in the emptiest lift thruster");
                        FlightChecks.expect("home without a refill in the air", refills == 0);
                        end();
                    } else {
                        FlightChecks.log("the pilot fills the tanks on the Moon, " + FlightChecks.topUp(ship, thrifty));
                        next(Leg.MOON_UP_SAME, ship);
                        look(90.0F);
                        lift(throttle);
                    }
                }
            }
            case MOON_UP_SAME -> {
                if (level.dimension() == SpaceTravel.SPACE) {
                    next(Leg.ROUND, ship);
                } else if (ticks == 200) {
                    FlightChecks.log(String.format("ten seconds on lever %d the ship is %.1f blocks up", throttle, at.y() - startY));
                    if (at.y() - startY < 5.0) {
                        next(Leg.MOON_UP, ship);
                        lift(15);
                    }
                }
            }
            case MOON_UP -> {
                if (level.dimension() == SpaceTravel.SPACE) {
                    next(Leg.ROUND, ship);
                }
            }
            case ROUND -> {
                lift(0);
                if (steer(ship, -at.x(), -at.z()) && turnLast < 3.0) {
                    FlightChecks.log(String.format("turned round in %.1f s on the nose jets, fastest %.0f deg/s", ticks / 20.0, turnMost));
                    next(Leg.TO_EARTH, ship);
                }
            }
            case TO_EARTH -> {
                if (level.dimension() == Level.OVERWORLD) {
                    FlightChecks.log(String.format("into Earth's sky at y %.0f, up %.1f, along %.1f", at.y(), speed.y(), Math.hypot(speed.x(), speed.z())));
                    next(Leg.EARTH_DOWN, ship);
                    jet(ship, 0);
                    main(0);
                } else {
                    cruise(ship, 0.0, EARTH_BODY);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------ what the pilot does

    private static void cruise(ServerSubLevel ship, double planetX, double body) {
        Vector3dc at = ship.logicalPose().position();
        double x = planetX - at.x();
        double z = -at.z();
        boolean straight = steer(ship, x, z);
        double left = Math.hypot(x, z) - body;
        if (ticks % 10 == 0) {
            main(left > (thrifty && planetX > 0.0 ? 0.0 : COAST) && (straight || FlightChecks.lever(ship.getLevel(), 1) > 0) ? 15 : 0);
        }
    }

    /** Swings the nose towards (x, z) with the jets, braking in time. True once it points there within three degrees. */
    private static boolean steer(ServerSubLevel ship, double x, double z) {
        Vector3d nose = ship.logicalPose().orientation().transform(new Vector3d(1.0, 0.0, 0.0));
        double off = Math.atan2(nose.x * z - nose.z * x, nose.x * x + nose.z * z);
        double turning = -RigidBodyHandle.of(ship).getAngularVelocity(new Vector3d()).y;
        double push = off - turning * Math.abs(turning) / 0.4 - turning * 0.3;
        if (ticks % 5 == 0) {
            jet(ship, Math.abs(push) < 0.04 ? 0 : push > 0 ? 1 : -1);
        }
        return Math.abs(off) < 0.052;
    }

    /** 1: the port jet, which swings the nose to starboard; -1 the other; 0 none. */
    private static void jet(ServerSubLevel ship, int which) {
        for (int i = 0; i < jets.size(); i++) {
            BlockState lever = ship.getLevel().getBlockState(jets.get(i));
            boolean wanted = which == (i == 0 ? 1 : -1);
            if (lever.hasProperty(BlockStateProperties.POWERED) && lever.getValue(BlockStateProperties.POWERED) != wanted) {
                FlightChecks.click(ship, FlightChecks.pilot(), jets.get(i));
            }
        }
    }

    /** Once its last setting has reached the thrusters, sets the lift lever for a climb of {@code wanted} blocks a second where {@code gravity} of Earth's pulls. */
    private static void climbAt(ServerSubLevel ship, double gravity, double wanted) {
        if (ticks < liftSetAt || ticks - liftSetAt >= LEVER_DELAY + 7) {
            double push = EARTH_WEIGHT * gravity + (wanted - ship.latestLinearVelocity.y()) * 0.5;
            lift((int) Math.max(0, Math.min(15, Math.round(push / (LIFT_PER_STEP * gravity)))));
        }
    }

    private static void lift(int want) {
        ServerSubLevel ship = FlightChecks.locate();
        if (ship != null && FlightChecks.lever(ship.getLevel(), 0) != want) {
            leverMoves++;
            liftSetAt = ticks;
            FlightChecks.labLever(0, want);
        }
    }

    private static void main(int want) {
        ServerSubLevel ship = FlightChecks.locate();
        if (ship != null && FlightChecks.lever(ship.getLevel(), 1) != want) {
            FlightChecks.labLever(1, want);
        }
    }

    /** Where nothing else says so, a ship comes out of a planet on the side its pilot looks to. */
    private static void look(float yaw) {
        FlightChecks.pilot().setYRot(yaw);
    }

    // ------------------------------------------------------------------------------------------ what is measured

    /** The signal on a lift thruster: what the sensor made of the lever. */
    private static int heard(ServerSubLevel ship) {
        BlockPos port = sensors.isEmpty() ? null : sensors.getFirst();
        return port == null ? -1 : ship.getLevel().getBestNeighborSignal(port.offset(0, -1, port.getZ() == sensors.getLast().getZ() ? 0 : port.getZ() < sensors.getLast().getZ() ? -1 : 1));
    }

    private static double clearance(ServerSubLevel ship) {
        Vector3dc at = ship.logicalPose().position();
        return ship.boundingBox().minY() - ship.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x()), (int) Math.floor(at.z()));
    }

    private static int lowestTank(ServerLevel level) {
        int least = Integer.MAX_VALUE;
        for (BlockPos pos : FlightChecks.thrusters()) {
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
            if (tank != null && level.getBlockState(pos).getValue(BlockStateProperties.FACING).getAxis().isVertical()) {
                least = Math.min(least, tank.getFluidInTank(0).getAmount());
            }
        }
        return least;
    }

    private static void gyroscope(ServerSubLevel ship) {
        var tag = FlightChecks.gyroscopeShows(ship);
        FlightChecks.log("the gyroscope shows: " + tag);
    }

    private static void next(Leg following, ServerSubLevel ship) {
        report(ship);
        if (following == Leg.HANDS_OFF || following == Leg.MOON_HOVER) {
            gyroscope(ship);
        }
        begin(following, ship);
    }

    private static void begin(Leg following, ServerSubLevel ship) {
        leg = following;
        ticks = still = leverMoves = 0;
        liftSetAt = -LEVER_DELAY;
        tiltSum = tiltMost = turnMost = fallLast = 0.0;
        startY = lowest = highest = ship.logicalPose().position().y();
        startFuel = FlightChecks.fuelLeft(ship);
        FlightChecks.log("=== " + leg.what);
    }

    private static void report(ServerSubLevel ship) {
        int now = FlightChecks.fuelLeft(ship);
        REPORT.add(String.format("%-36s %4d s   tilt %4.1f on average, %4.1f at most   turned %5.1f deg/s at most, %4.1f at the end   %s", leg.what, ticks / 20, tiltSum / Math.max(1, ticks), tiltMost, turnMost,
                turnLast, now <= startFuel ? (startFuel - now) + " mB" : "filled again"));
    }

    private static void end() {
        ServerSubLevel ship = FlightChecks.locate();
        if (ship != null) {
            report(ship);
        }
        REPORT.forEach(line -> FlightChecks.log("LEG " + line));
        FlightChecks.log("the tanks were filled again " + refills + " times");
        FlightChecks.finish();
    }
}
