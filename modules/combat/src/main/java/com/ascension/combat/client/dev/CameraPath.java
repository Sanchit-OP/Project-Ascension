package com.ascension.combat.client.dev;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * A development aid for filming the trailer, dormant unless a file named {@code camera-path.txt} sits in the game directory
 * (it is deleted, so it arms one run): it opens the singleplayer world {@code gallery-world} and plays the script in
 * {@code camera-plan.txt}, which flies the camera along key frames, smoothly and the same every time, and can start and
 * stop OBS's recording around it.
 *
 * <p>The camera is moved <b>every rendered frame</b>, not every tick: a spectator's position belongs to the client, so the
 * local player's position, rotation and previous-position fields are all set from {@link RenderFrameEvent.Pre} (which runs
 * after the ticks and the mouse, just before the frame is drawn), leaving nothing for the renderer to interpolate. No mixin.
 * The server follows from the client's ordinary movement packets, as it does for any spectator.
 *
 * <p>One command a line, {@code #} starts a comment. Every command of {@link GalleryShots} works ({@code size}, {@code fov},
 * {@code dist}, {@code hide}, {@code show}, {@code cmd}, {@code tp}, {@code ground}, {@code wait}, {@code shot}, {@code quit}
 * and the rest), and:
 * <ul>
 *   <li>{@code world NAME}: open this save instead of {@code gallery-world};</li>
 *   <li>{@code key T DIM X Y Z YAW PITCH [FOV]}: a key frame T seconds into a path, X Y Z where the <b>camera</b> (the eye)
 *       is, not the feet a {@code tp} line names. A run of key lines is one path, flown where it stands in the script; a key
 *       in another dimension starts a new path. The camera must already be in that dimension. Before a path flies, the
 *       curve is checked against the blocks around it and the closest approach is logged (a warning under
 *       {@value #CLEARANCE} blocks); while it flies, every frame whose eye is inside a solid block is logged;</li>
 *   <li>{@code probe X Y Z}: log how far the camera could see from that eye point along each axis, to map a room;</li>
 *   <li>{@code heights X1 Z1 X2 Z2 STEP}: log a grid of surface heights over a rectangle, from the loaded chunks;</li>
 *   <li>{@code at T cmd TEXT}, between the keys of a path: run a command T seconds into it (the ring lights mid-crane);
 *       {@code at T emerge X Y Z} raises a Warden at that moment;</li>
 *   <li>{@code follow NAME [look]}: the next path's X Y Z are offsets from the player (or custom-named entity) called NAME,
 *       read every frame from the client's interpolated copy; with {@code look}, its yaw and pitch are added to the
 *       angles facing it, so 0 0 keeps it centred. Plain Minecraft, no ship code: a ship is filmed by following its pilot;</li>
 *   <li>{@code follow NAME behind}: a camera on the actor's back, turning with them: X Y Z are right, up and back in the
 *       actor's own frame, and the camera faces where the actor faces, the keys' yaw and pitch added; the actor's facing is
 *       smoothed over about {@value #BEHIND_SMOOTHING} s so a flick of the mouse does not whip the camera;</li>
 *   <li>{@code watch NAME}: the next path's keys stay where they are, but the camera turns to keep NAME centred, its keys'
 *       yaw and pitch added as offsets (a dragon passing over, a ship lifting off past a fixed camera);</li>
 *   <li>{@code emerge X Y Z}: spawn a Warden as a shrieker does, so it plays its rise out of the floor (single player);</li>
 *   <li>{@code server HOST[:PORT]}: join that server instead of opening a world; {@code cmd} lines are then sent as chat
 *       commands (the camera's player must be an operator), and {@code ground}, {@code locate}, {@code bbox} and
 *       {@code emerge}, which need the server's side, do nothing;</li>
 *   <li>{@code ready [TICKS]}: teleport to the first key of the next path, take its field of view, and wait TICKS
 *       (default 200) for the chunks;</li>
 *   <li>{@code ease}: the next path starts and ends at rest instead of at speed;</li>
 *   <li>{@code fps N} (10 to 260, 260 is unlimited) and {@code vsync on|off}: the frame limit and vsync for this run;</li>
 *   <li>{@code hand on|off}: the first-person hand with no HUD around it (vanilla hides the hand with the HUD);</li>
 *   <li>{@code rec start}: start OBS recording and wait until OBS says it has started;</li>
 *   <li>{@code rec stop [NAME]}: stop it and wait for the file; with NAME, copy it to {@code camera-takes/NAME.mkv} in the
 *       game directory;</li>
 *   <li>{@code standby}: once the script has run out, stay in the world and play the next plan dropped in the game
 *       directory as {@code camera-next.txt} (read once a second, then deleted; its {@code server}, {@code world} and
 *       {@code standby} lines are ignored), so a camera on a server stays connected between shots. A next plan whose first
 *       line is {@code cut} ends the path being flown and plays at once.</li>
 *   <li>{@code shaders auto}: Iris shaders off in space and on the Moon (the packs draw them wrong) and on everywhere else,
 *       switched by the camera's own world as it changes. A follow path also outlives a change of world: when the actor
 *       is out of sight, the camera holds still and, on a server, teleports to them every two seconds until seen.</li>
 * </ul>
 * Each also prints a {@code [camera]} line, so a script reading the log can follow along when OBS is not reachable.
 */
public final class CameraPath {

    private static final String DEFAULT_WORLD = "gallery-world";

    /** The least distance, in blocks, a path should keep from any solid block. */
    static final double CLEARANCE = 1.5;

    /** A path in the script: one dimension, its curve, the line it started on. */
    private record Flight(ResourceKey<Level> dimension, CameraSpline spline, int line, List<Cue> cues, String follow, boolean look,
            boolean offsets, boolean behind) {
    }

    /** {@code at T cmd TEXT} or {@code at T emerge X Y Z}: a command run T seconds into a path; command is "cmd TEXT" or "emerge X Y Z". */
    private record Cue(double time, String command) {
    }

    private static DevScript script;

    /** The file a camera on {@code standby} plays next. */
    private static final String NEXT_PLAN = "camera-next.txt";
    private static boolean standby;
    /** Shaders switched by world (space and the Moon off), and the world they were last switched for. */
    private static boolean shadersAuto;
    private static String shadersFor;
    /** When the camera last teleported to an actor it could not see. */
    private static long lastFetchNanos;
    /** {@code hand on}: the first-person hand drawn with no HUD around it (vanilla hides the hand with the HUD). */
    private static boolean handOnly;
    private static int standbyTicks;

    /** How long, in seconds, a {@code follow NAME behind} camera takes to catch up most of a turn of the actor's. */
    static final double BEHIND_SMOOTHING = 0.35;
    /** The actor's facing as the behind camera last used it, smoothed; NaN until the first frame of a path. */
    private static double behindYaw = Double.NaN;
    private static long behindNanos;

    /** The path being flown, or null. Numbers and keys only, never the player (ADR-0007). */
    private static Flight flying;
    private static long startNanos;
    private static long lastFrameNanos;
    private static int frames;
    private static long longestFrameNanos;
    private static int framesInside;
    private static int nextCue;
    /** The entity a {@code follow} path tracks, by network id (never the entity itself, ADR-0007); -1 for none found. */
    private static int followId = -1;
    /** How close a follow or watch target came to the eye on this path, and when (path seconds); NaN until seen. */
    private static double nearestTarget = Double.NaN;
    private static double nearestTargetAt;
    private static double trackElapsed;
    private static BlockPos insideAt;

    /** The field of view the last path ended on, held until the next path or a {@code fov} line; NaN for none. */
    private static double heldFov = Double.NaN;

    private CameraPath() {
    }

    private record Line(int number, String text, String[] t) {
    }

    public static void register(IEventBus gameBus) {
        if (!DevScript.armed("camera-path.txt")) {
            return;
        }

        List<String> raw;
        try {
            raw = Files.readAllLines(FMLPaths.GAMEDIR.get().resolve("camera-plan.txt"));
        } catch (IOException e) {
            System.out.println("[camera] no camera-plan.txt: " + e);
            return;
        }

        List<Line> lines = new ArrayList<>();
        String world = DEFAULT_WORLD;
        String server = null;
        for (int i = 0; i < raw.size(); i++) {
            String text = raw.get(i).contains("#") ? raw.get(i).substring(0, raw.get(i).indexOf('#')).trim() : raw.get(i).trim();
            if (text.isEmpty()) {
                continue;
            }
            String[] t = text.split("\\s+");
            if (t[0].equals("world") && t.length > 1) {
                world = t[1];
            } else if (t[0].equals("server") && t.length > 1) {
                server = t[1];
            } else if (t[0].equals("standby")) {
                standby = true;
            } else if (t[0].equals("shaders") && t.length > 1 && t[1].equals("auto")) {
                shadersAuto = true;
            } else {
                lines.add(new Line(i + 1, text, t));
            }
        }

        script = new DevScript("camera", world);
        if (server != null) {
            script.connectTo(server);
        }
        script.add(160, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            mc.options.bobView().set(false);
        });
        try {
            build(lines);
        } catch (RuntimeException e) { // a broken plan must never stop the game from starting
            System.out.println("[camera] cannot read camera-plan.txt: " + e);
            return;
        }

        gameBus.addListener(CameraPath::onTick);
        gameBus.addListener(CameraPath::onFrame);
        gameBus.addListener(CameraPath::onFov);
        gameBus.addListener(CameraPath::onLoggingOut);
        gameBus.addListener(CameraPath::onGui);
    }

    /** With {@code hand on} the HUD is switched on (so the hand draws) but none of it is painted. */
    private static void onGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (handOnly) {
            event.setCanceled(true);
        }
    }

    /** Turns the lines into script steps; paths are gathered first so {@code ready} can look ahead to the next one. */
    private static void build(List<Line> lines) {
        List<Object> items = new ArrayList<>(); // a Line, or a Flight
        boolean ease = false;
        String follow = null;
        boolean look = false;
        boolean offsets = false;
        boolean behind = false;
        int i = 0;
        while (i < lines.size()) {
            Line line = lines.get(i);
            if (line.t()[0].equals("ease")) {
                ease = true;
                i++;
                continue;
            }
            if (line.t()[0].equals("follow") && line.t().length > 1) {
                follow = line.t()[1];
                look = line.t().length > 2 && line.t()[2].equals("look");
                behind = line.t().length > 2 && line.t()[2].equals("behind");
                offsets = true;
                i++;
                continue;
            }
            if (line.t()[0].equals("watch") && line.t().length > 1) {
                follow = line.t()[1];
                look = true;
                offsets = false;
                behind = false;
                i++;
                continue;
            }
            if (line.t()[0].equals("at")) {
                System.out.println("[camera] line " + line.number() + ": 'at' belongs between the keys of a path");
                i++;
                continue;
            }
            if (!line.t()[0].equals("key")) {
                items.add(line);
                i++;
                continue;
            }

            // A run of keys in one dimension.
            String dimension = dimensionOf(line);
            List<CameraSpline.Key> keys = new ArrayList<>();
            List<Cue> cues = new ArrayList<>();
            int first = line.number();
            while (i < lines.size() && (lines.get(i).t()[0].equals("at")
                    || (lines.get(i).t()[0].equals("key") && dimensionOf(lines.get(i)).equals(dimension)))) {
                String[] t = lines.get(i).t();
                if (t[0].equals("at")) {
                    // at T cmd TEXT, or at T emerge X Y Z
                    String text = lines.get(i).text();
                    int cmd = text.indexOf(" cmd ");
                    if (t.length >= 4 && cmd >= 0) {
                        cues.add(new Cue(Double.parseDouble(t[1]), "cmd " + text.substring(cmd + 5).trim()));
                    } else if (t.length == 6 && t[2].equals("emerge")) {
                        cues.add(new Cue(Double.parseDouble(t[1]), "emerge " + t[3] + " " + t[4] + " " + t[5]));
                    } else {
                        System.out.println("[camera] line " + lines.get(i).number() + ": at T cmd TEXT, or at T emerge X Y Z");
                    }
                    i++;
                    continue;
                }
                try {
                    keys.add(new CameraSpline.Key(Double.parseDouble(t[1]), Double.parseDouble(t[3]), Double.parseDouble(t[4]),
                            Double.parseDouble(t[5]), Double.parseDouble(t[6]), Double.parseDouble(t[7]),
                            t.length > 8 ? Double.parseDouble(t[8]) : Double.NaN));
                } catch (RuntimeException e) {
                    System.out.println("[camera] cannot read the key on line " + lines.get(i).number() + " '" + lines.get(i).text()
                            + "' (key T DIM X Y Z YAW PITCH [FOV]): " + e);
                }
                i++;
            }
            try {
                cues.sort(java.util.Comparator.comparingDouble(Cue::time));
                items.add(new Flight(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension)),
                        new CameraSpline(keys, ease), first, List.copyOf(cues), follow, look, offsets, behind));
            } catch (RuntimeException e) {
                System.out.println("[camera] the path from line " + first + " is left out: " + e.getMessage());
            }
            ease = false;
            follow = null;
            look = false;
            offsets = false;
            behind = false;
        }

        for (int k = 0; k < items.size(); k++) {
            if (items.get(k) instanceof Flight flight) {
                script.addUntil(() -> fly(flight), () -> flying == null, 2);
                continue;
            }

            Line line = (Line) items.get(k);
            String[] t = line.t();
            try {
                switch (t[0]) {
                    case "ready" -> {
                        Flight next = null;
                        for (int j = k + 1; j < items.size() && next == null; j++) {
                            if (items.get(j) instanceof Flight f) {
                                next = f;
                            }
                        }
                        if (next == null) {
                            System.out.println("[camera] line " + line.number() + ": 'ready' has no path after it");
                            continue;
                        }
                        double[] p = next.spline().sample(0);
                        String dim = next.dimension().location().toString();
                        boolean fov = next.spline().hasFov();
                        script.add(t.length > 1 ? Integer.parseInt(t[1]) : 200, () -> {
                            LocalPlayer player = Minecraft.getInstance().player;
                            double feet = p[CameraSpline.Y] - (player == null ? 1.62 : player.getEyeHeight());
                            GalleryShots.command(GalleryShots.teleport(dim, str(p[CameraSpline.X]), str(feet),
                                    str(p[CameraSpline.Z]), str(p[CameraSpline.YAW]), str(p[CameraSpline.PITCH])));
                            // Hold the path's first field of view already, or the take opens on a zoom snap.
                            heldFov = fov ? p[CameraSpline.FOV] : Double.NaN;
                        });
                    }
                    case "rec" -> rec(line);
                    case "emerge" -> {
                        BlockPos at = BlockPos.containing(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]));
                        script.add(2, () -> emerge(at));
                    }
                    case "heights" -> {
                        int[] v = new int[5];
                        for (int n = 0; n < 5; n++) {
                            v[n] = Integer.parseInt(t[n + 1]);
                        }
                        script.add(2, () -> heights(v[0], v[1], v[2], v[3], Math.max(1, v[4])));
                    }
                    case "probe" -> {
                        Vec3 at = new Vec3(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]));
                        script.add(2, () -> probe(at));
                    }
                    case "fps" -> script.add(2, () -> Minecraft.getInstance().options.framerateLimit().set(Integer.parseInt(t[1])));
                    case "vsync" -> script.add(2, () -> Minecraft.getInstance().options.enableVsync().set(t[1].equals("on")));
                    case "hand" -> script.add(2, () -> {
                        handOnly = t[1].equals("on");
                        Minecraft.getInstance().options.hideGui = !handOnly;
                    });
                    case "fov" -> {
                        GalleryShots.plan(script, t, line.text());
                        script.add(0, () -> heldFov = Double.NaN);
                    }
                    default -> {
                        if (!GalleryShots.plan(script, t, line.text())) {
                            System.out.println("[camera] unknown command on line " + line.number() + ": " + line.text());
                        }
                    }
                }
            } catch (RuntimeException e) {
                System.out.println("[camera] cannot read line " + line.number() + " '" + line.text() + "': " + e);
            }
        }
    }

    private static String dimensionOf(Line key) {
        return key.t().length > 2 ? key.t()[2] : "";
    }

    private static String str(double value) {
        return Double.toString(value);
    }

    /** {@code rec start} and {@code rec stop [NAME]}: OBS over its WebSocket, holding the script until OBS answers. */
    private static void rec(Line line) {
        String[] t = line.t();
        boolean start = t.length > 1 && t[1].equals("start");
        if (!start && !(t.length > 1 && t[1].equals("stop"))) {
            System.out.println("[camera] line " + line.number() + ": rec start, or rec stop [NAME]");
            return;
        }
        String name = !start && t.length > 2 ? t[2] : null;

        AtomicReference<CompletableFuture<String>> asked = new AtomicReference<>();
        script.addUntil(() -> {
            System.out.println("[camera] rec " + (start ? "start" : "stop") + (name == null ? "" : " " + name));
            try {
                asked.set(start ? ObsRecorder.start() : ObsRecorder.stop());
            } catch (Throwable e) { // java.net.http missing from the module layer, say: carry on with the markers alone.
                asked.set(CompletableFuture.failedFuture(e));
            }
        }, () -> {
            if (!asked.get().isDone()) {
                return false;
            }
            try {
                String file = asked.get().join();
                if (start) {
                    System.out.println("[camera] OBS is recording");
                } else if (name != null && !file.isEmpty()) {
                    Path copy = ObsRecorder.copy(file, FMLPaths.GAMEDIR.get().resolve("camera-takes"), name);
                    System.out.println("[camera] OBS wrote " + file + ", copied to " + copy);
                } else {
                    System.out.println("[camera] OBS wrote " + file);
                }
            } catch (Exception e) {
                System.out.println("[camera] OBS did not " + (start ? "start" : "stop") + " recording, carrying on: " + e);
            }
            return true;
        }, 0);
    }

    private static void fly(Flight flight) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.level().dimension().equals(flight.dimension())) {
            System.out.println("[camera] the path from line " + flight.line() + " is in " + flight.dimension().location()
                    + " but the camera is in " + (player == null ? "no world" : player.level().dimension().location())
                    + ": put a tp or ready before it; skipped");
            return;
        }
        if (!player.isSpectator()) {
            System.out.println("[camera] the camera is not in spectator mode; the path may hit things (cmd gamemode spectator)");
        }

        System.out.println("[camera] path from line " + flight.line() + ": " + String.format("%.2f", flight.spline().duration()) + " s");
        if (!flight.offsets()) {
            preflight(player.level(), flight);
        }
        behindYaw = Double.NaN;
        if (flight.follow() != null) {
            followId = findFollowed(flight.follow());
            System.out.println("[camera] " + (flight.offsets() ? "following " : "watching ") + flight.follow()
                    + (flight.offsets() && flight.look() ? ", looking at it" : "")
                    + (followId < 0 ? ": not in sight yet, looked for every frame" : ""));
        }
        nextCue = 0;
        nearestTarget = Double.NaN;
        startNanos = -1;
        framesInside = 0;
        insideAt = null;
        frames = 0;
        longestFrameNanos = 0;
        heldFov = Double.NaN;
        flying = flight;
    }

    /** A player with this name, or else an entity with this custom name, in the client's world; its id, or -1. */
    private static int findFollowed(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return -1;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player) {
                continue;
            }
            boolean named = entity instanceof Player other ? other.getGameProfile().getName().equals(name)
                    : entity.hasCustomName() && entity.getCustomName().getString().equals(name);
            if (named) {
                return entity.getId();
            }
        }
        return -1;
    }

    /**
     * Turns a follow path's sample into the camera: the keys' X Y Z are offsets from the followed entity's position as drawn
     * this frame (the client's interpolated copy); with {@code look}, yaw and pitch are added to the angles that face it.
     */
    /**
     * A camera on the actor's back: the key's X Y Z turned into the actor's frame (right, up, back) by the actor's smoothed
     * facing, and the camera facing that way, the key's yaw and pitch added.
     */
    private static void behind(Entity target, double[] p, float partialTick, Vec3 at) {
        long now = System.nanoTime();
        double facing = target.getViewYRot(partialTick);
        if (Double.isNaN(behindYaw)) {
            behindYaw = facing;
        } else {
            double dt = Math.min(0.1, (now - behindNanos) / 1e9);
            double turn = ((facing - behindYaw) % 360 + 540) % 360 - 180; // the short way round
            behindYaw += turn * (1 - Math.exp(-dt / BEHIND_SMOOTHING));
        }
        behindNanos = now;
        double yaw = Math.toRadians(behindYaw);
        double rightX = -Math.cos(yaw);
        double rightZ = -Math.sin(yaw);
        double backX = Math.sin(yaw);
        double backZ = -Math.cos(yaw);
        double right = p[CameraSpline.X];
        double up = p[CameraSpline.Y];
        double back = p[CameraSpline.Z];
        p[CameraSpline.X] = at.x + right * rightX + back * backX;
        p[CameraSpline.Y] = at.y + up;
        p[CameraSpline.Z] = at.z + right * rightZ + back * backZ;
        p[CameraSpline.YAW] += behindYaw;
        double distance = Math.sqrt(right * right + up * up + back * back);
        if (Double.isNaN(nearestTarget) || distance < nearestTarget) {
            nearestTarget = distance;
            nearestTargetAt = trackElapsed;
        }
    }

    private static void track(Minecraft mc, Flight flight, double[] p, float partialTick) {
        Entity target = followId < 0 || mc.level == null ? null : mc.level.getEntity(followId);
        if (target == null) {
            followId = findFollowed(flight.follow()); // out of the client's range, or not yet loaded
            target = followId < 0 || mc.level == null ? null : mc.level.getEntity(followId);
            if (target == null) {
                if (flight.offsets() && mc.player != null) { // hold still rather than jump to the offsets as a position
                    p[CameraSpline.X] = mc.player.getX();
                    p[CameraSpline.Y] = mc.player.getEyeY();
                    p[CameraSpline.Z] = mc.player.getZ();
                    p[CameraSpline.YAW] = mc.player.getYRot();
                    p[CameraSpline.PITCH] = mc.player.getXRot();
                    if (mc.getSingleplayerServer() == null && System.nanoTime() - lastFetchNanos > 2_000_000_000L) {
                        lastFetchNanos = System.nanoTime();
                        System.out.println("[camera] " + flight.follow() + " not in sight: teleporting to them");
                        GalleryShots.command("tp @s " + flight.follow());
                    }
                }
                return;
            }
        }
        Vec3 at = target.getPosition(partialTick);
        if (flight.behind()) {
            behind(target, p, partialTick, at);
            return;
        }
        if (flight.offsets()) {
            p[CameraSpline.X] += at.x;
            p[CameraSpline.Y] += at.y;
            p[CameraSpline.Z] += at.z;
        }
        double cx = at.x - p[CameraSpline.X];
        double cy = at.y + target.getBbHeight() * 0.5 - p[CameraSpline.Y];
        double cz = at.z - p[CameraSpline.Z];
        double distance = Math.sqrt(cx * cx + cy * cy + cz * cz);
        if (Double.isNaN(nearestTarget) || distance < nearestTarget) {
            nearestTarget = distance;
            nearestTargetAt = trackElapsed;
        }
        if (flight.look()) {
            double dx = at.x - p[CameraSpline.X];
            double dy = at.y + target.getBbHeight() * 0.5 - p[CameraSpline.Y];
            double dz = at.z - p[CameraSpline.Z];
            double yaw = Math.toDegrees(Math.atan2(-dx, dz));
            double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            p[CameraSpline.YAW] += yaw;
            p[CameraSpline.PITCH] = Math.max(-90, Math.min(90, p[CameraSpline.PITCH] + pitch));
        }
    }

    /** {@code emerge X Y Z}: a Warden spawned as a shrieker spawns one, so it plays its rise out of the floor (single player). */
    private static void emerge(BlockPos at) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            System.out.println("[camera] emerge needs single player");
            return;
        }
        java.util.UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                var warden = EntityType.WARDEN.spawn(player.serverLevel(), at, MobSpawnType.TRIGGERED);
                System.out.println("[camera] emerge: " + (warden == null ? "no Warden spawned" : "a Warden rises at " + at.toShortString()));
            }
        });
    }

    /** Walks the curve every 20 ms and logs how close it comes to a solid block, and where. */
    private static void preflight(Level level, Flight flight) {
        CameraSpline spline = flight.spline();
        CameraClearance.Near closest = null;
        double closestAt = 0;
        double firstTooClose = -1;
        for (double t = 0; t <= spline.duration() + 1e-9; t += 0.02) {
            double[] p = spline.sample(t);
            CameraClearance.Near near = CameraClearance.nearest(level, new Vec3(p[CameraSpline.X], p[CameraSpline.Y], p[CameraSpline.Z]));
            if (closest == null || near.distance() < closest.distance()) {
                closest = near;
                closestAt = t;
            }
            if (firstTooClose < 0 && near.distance() < CLEARANCE) {
                firstTooClose = t;
            }
        }
        System.out.println(String.format("[camera] clearance: closest at %.2f s, ", closestAt) + closest.describe()
                + (firstTooClose < 0 ? ", the whole path keeps " + CLEARANCE + " blocks"
                        : String.format("; WARNING: closer than %.1f blocks from %.2f s", CLEARANCE, firstTooClose)));
    }

    /**
     * {@code heights X1 Z1 X2 Z2 STEP}: the surface height (the top of anything solid or liquid, leaves included) every
     * STEP blocks over that rectangle, one row per z, from the client's loaded chunks; "-" where no chunk is loaded.
     */
    private static void heights(int x1, int z1, int x2, int z2, int step) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        System.out.println("[camera] heights " + mc.level.dimension().location() + " x " + Math.min(x1, x2) + ".." + Math.max(x1, x2)
                + " step " + step);
        for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z += step) {
            StringBuilder row = new StringBuilder("[camera] heights z=" + z + ":");
            for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x += step) {
                boolean loaded = mc.level.getChunkSource().hasChunk(x >> 4, z >> 4);
                row.append(' ').append(loaded
                        ? Integer.toString(mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z))
                        : "-");
            }
            System.out.println(row);
        }
    }

    /** {@code probe X Y Z}: free distance from an eye point along each axis, and the nearest block. */
    private static void probe(Vec3 at) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Level level = player.level();
        System.out.println(String.format("[camera] probe %.2f %.2f %.2f: +x %.1f -x %.1f +y %.1f -y %.1f +z %.1f -z %.1f; nearest ",
                at.x, at.y, at.z,
                CameraClearance.free(level, at, new Vec3(1, 0, 0), 32), CameraClearance.free(level, at, new Vec3(-1, 0, 0), 32),
                CameraClearance.free(level, at, new Vec3(0, 1, 0), 32), CameraClearance.free(level, at, new Vec3(0, -1, 0), 32),
                CameraClearance.free(level, at, new Vec3(0, 0, 1), 32), CameraClearance.free(level, at, new Vec3(0, 0, -1), 32))
                + CameraClearance.nearest(level, at).describe());
    }

    private static void onTick(ClientTickEvent.Post event) {
        script.tick(Minecraft.getInstance());
        if (shadersAuto) {
            autoShaders();
        }
        if (standby && ++standbyTicks % 20 == 0) {
            playNext();
        }
    }

    /** Shaders off in space and on the Moon, on elsewhere, through Iris's public API by name (no compile dependency). */
    private static void autoShaders() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        String dim = mc.level.dimension().location().toString();
        if (dim.equals(shadersFor)) {
            return;
        }
        shadersFor = dim;
        boolean on = !dim.equals("ascension_worlds:space") && !dim.equals("ascension_worlds:moon");
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
            Class<?> configType = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig");
            if ((boolean) configType.getMethod("areShadersEnabled").invoke(config) != on) {
                configType.getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            }
            System.out.println("[camera] shaders " + (on ? "on" : "off") + " in " + dim);
        } catch (ReflectiveOperationException | LinkageError e) {
            System.out.println("[camera] cannot switch shaders: " + e);
        }
    }

    /** On standby: if a next plan has been dropped in, read it, delete it, and add its steps to the script. */
    private static void playNext() {
        Path next = FMLPaths.GAMEDIR.get().resolve(NEXT_PLAN);
        if (!Files.exists(next)) {
            return;
        }
        List<String> raw;
        try {
            raw = Files.readAllLines(next);
        } catch (IOException e) {
            return; // still being written: try again next second
        }
        boolean cut = raw.stream().map(String::trim).filter(l -> !l.isEmpty() && !l.startsWith("#")).findFirst()
                .map(l -> l.equals("cut")).orElse(false);
        if (!script.idle() && !(cut && flying != null)) {
            return; // played once the script has run out; a cut only ends a path in flight, never the plan's other steps
        }
        try {
            Files.deleteIfExists(next);
        } catch (IOException e) {
            return;
        }
        if (cut && flying != null) {
            System.out.println("[camera] cut: the path from line " + flying.line() + " ends here");
            flying = null;
        }
        if (cut) {
            script.skipRest();
        }
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            String text = raw.get(i).contains("#") ? raw.get(i).substring(0, raw.get(i).indexOf('#')).trim() : raw.get(i).trim();
            String[] t = text.split("\\s+");
            if (text.isEmpty() || t[0].equals("server") || t[0].equals("world") || t[0].equals("standby") || t[0].equals("cut")) {
                continue;
            }
            lines.add(new Line(i + 1, text, t));
        }
        System.out.println("[camera] playing " + NEXT_PLAN + " (" + lines.size() + " lines)");
        try {
            build(lines);
        } catch (RuntimeException e) {
            System.out.println("[camera] cannot read " + NEXT_PLAN + ": " + e);
        }
    }

    /** Puts the camera on the curve for this frame. Real time, so the speed is right whatever the frame rate. */
    private static void onFrame(RenderFrameEvent.Pre event) {
        Flight flight = flying;
        if (flight == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !flight.offsets() && !player.level().dimension().equals(flight.dimension())) {
            System.out.println("[camera] the camera left the path's dimension; stopped");
            flying = null;
            return;
        }

        long now = System.nanoTime();
        if (startNanos < 0) {
            startNanos = now;
        } else {
            longestFrameNanos = Math.max(longestFrameNanos, now - lastFrameNanos);
        }
        lastFrameNanos = now;
        frames++;

        CameraSpline spline = flight.spline();
        double elapsed = (now - startNanos) / 1e9;
        double[] p = spline.sample(elapsed);
        if (flight.follow() != null) {
            trackElapsed = elapsed;
            track(mc, flight, p, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
        while (nextCue < flight.cues().size() && flight.cues().get(nextCue).time() <= elapsed) {
            Cue cue = flight.cues().get(nextCue++);
            System.out.println(String.format("[camera] at %.2f s: %s", elapsed, cue.command()));
            if (cue.command().startsWith("emerge ")) {
                String[] e = cue.command().split(" ");
                emerge(BlockPos.containing(Double.parseDouble(e[1]), Double.parseDouble(e[2]), Double.parseDouble(e[3])));
            } else {
                GalleryShots.command(cue.command().substring(4));
            }
        }
        place(player, p);
        CameraClearance.Near inside = CameraClearance.inside(player.level(),
                new Vec3(p[CameraSpline.X], p[CameraSpline.Y], p[CameraSpline.Z]));
        if (inside != null) {
            framesInside++;
            if (!inside.pos().equals(insideAt)) {
                System.out.println(String.format("[camera] frame %d (%.2f s): the eye is inside ", frames, elapsed)
                        + inside.describe().replace("0.00 blocks from ", ""));
            }
        }
        insideAt = inside == null ? null : inside.pos();
        if (spline.hasFov()) {
            heldFov = p[CameraSpline.FOV];
        }

        if (elapsed >= spline.duration()) {
            double fps = elapsed > 0 ? (frames - 1) / elapsed : 0;
            System.out.println("[camera] path from line " + flight.line() + " done: " + frames + " frames in "
                    + String.format("%.2f s (%.1f fps), longest frame %.1f ms", elapsed, fps, longestFrameNanos / 1e6)
                    + (framesInside == 0 ? ", no frame inside a block" : ", " + framesInside + " frame(s) inside blocks")
                    + (flight.follow() == null ? "" : Double.isNaN(nearestTarget) ? ", " + flight.follow() + " never seen"
                            : String.format(", %s came within %.1f blocks at %.2f s", flight.follow(), nearestTarget, nearestTargetAt)));
            flying = null;
        }
    }

    /** Position, rotation and the previous-frame copies of both, so the renderer has nothing to interpolate. */
    private static void place(LocalPlayer player, double[] p) {
        double x = p[CameraSpline.X];
        double y = p[CameraSpline.Y] - player.getEyeHeight(); // the key names the eye; the player's position is the feet
        double z = p[CameraSpline.Z];
        float yaw = (float) p[CameraSpline.YAW];
        float pitch = (float) p[CameraSpline.PITCH];

        player.setDeltaMovement(Vec3.ZERO);
        player.setPos(x, y, z);
        player.xo = x;
        player.yo = y;
        player.zo = z;
        player.xOld = x;
        player.yOld = y;
        player.zOld = z;
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        player.xBob = pitch;
        player.xBobO = pitch;
        player.yBob = yaw;
        player.yBobO = yaw;
    }

    private static void onFov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && !Double.isNaN(heldFov)) {
            event.setFOV(heldFov);
        }
    }

    /** Teardown: leaving the world ends any path. */
    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        flying = null;
        heldFov = Double.NaN;
    }
}
