package com.ascension.compat.sable.internal.client.dev;

import com.ascension.worlds.client.dev.ShaderLab;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3dc;

/**
 * A development aid of the ship lab ({@code FlightChecks}, {@code lab=true}), in a client only: is a ship's flight smooth? It writes down
 * where the ship is on the server in every tick ({@code shader-lab/ship-server.tsv}) and where it is drawn and where the eye is in every
 * frame ({@code shader-lab/ship-client.tsv}), and gives the shader lab's camera the ship to follow. Never registered in an ordinary game.
 */
public final class ShipProbe {

    private static BufferedWriter server;
    private static BufferedWriter client;

    private ShipProbe() {
    }

    public static void register() {
        Path folder = FMLPaths.GAMEDIR.get().resolve("shader-lab");
        try {
            Files.createDirectories(folder);
            server = Files.newBufferedWriter(folder.resolve("ship-server.tsv"));
            client = Files.newBufferedWriter(folder.resolve("ship-client.tsv"));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        ShaderLab.subject("ship", ShipProbe::drawnAt);
        NeoForge.EVENT_BUS.addListener(ShipProbe::onServerTick);
        NeoForge.EVENT_BUS.addListener(ShipProbe::onFrame);
    }

    private static Pose3dc drawn(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientSubLevelContainer ships = mc.level == null ? null : (ClientSubLevelContainer) SubLevelContainer.getContainer(mc.level);
        return ships == null || ships.getAllSubLevels().isEmpty() ? null : ((ClientSubLevel) ships.getAllSubLevels().getFirst()).renderPose(partialTick);
    }

    private static Vec3 drawnAt(float partialTick) {
        Pose3dc ship = drawn(partialTick);
        return ship == null ? null : new Vec3(ship.position().x(), ship.position().y(), ship.position().z());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (Object ship : SubLevelContainer.getContainer(level).getAllSubLevels()) {
                Vector3dc at = ((ServerSubLevel) ship).logicalPose().position();
                var turn = ((ServerSubLevel) ship).logicalPose().orientation();
                write(server, "%d\t%d\t%.4f\t%.4f\t%.4f\t%.5f\t%.5f\t%.5f\t%.5f", System.nanoTime(), level.getGameTime(), at.x(), at.y(), at.z(),
                        turn.x(), turn.y(), turn.z(), turn.w());
            }
        }
    }

    private static void onFrame(RenderFrameEvent.Post event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Pose3dc pose = drawn(partial);
        Vec3 ship = drawnAt(partial);
        if (ship != null) {
            Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            write(client, "%d\t%d\t%.4f\t%.4f\t%.4f\t%.4f\t%.4f\t%.4f\t%.4f\t%.5f\t%.5f\t%.5f\t%.5f", System.nanoTime(), Minecraft.getInstance().level.getGameTime(), partial,
                    ship.x, ship.y, ship.z, eye.x, eye.y, eye.z,
                    pose.orientation().x(), pose.orientation().y(), pose.orientation().z(), pose.orientation().w());
        }
    }

    private static void write(BufferedWriter to, String format, Object... values) {
        try {
            to.write(String.format(Locale.ROOT, format, values));
            to.write('\n');
            if ((System.nanoTime() & 63) == 0) {
                to.flush();
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
