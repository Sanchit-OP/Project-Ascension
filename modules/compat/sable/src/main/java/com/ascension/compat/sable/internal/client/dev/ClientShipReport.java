package com.ascension.compat.sable.internal.client.dev;

import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;

/**
 * A development aid for {@code WorldLeakChecks} (its {@code call} command reaches this by name, since ascension-worlds does not know
 * Sable): prints the ships this client can see, so a script can show that one left behind is there again after coming back.
 */
public final class ClientShipReport {

    private ClientShipReport() {
    }

    public static void report(String label) {
        Minecraft mc = Minecraft.getInstance();
        ClientSubLevelContainer ships = mc.level == null ? null : SubLevelContainer.getContainer(mc.level);
        if (ships == null || mc.player == null) {
            System.out.println("[world-leak] ships " + label + ": no world");
            return;
        }
        System.out.println("[world-leak] ships " + label + ": " + ships.getAllSubLevels().size() + " in " + mc.level.dimension().location()
                + ", player at " + mc.player.position() + (mc.player.isPassenger() ? ", riding" : ""));
        for (ClientSubLevel ship : ships.getAllSubLevels()) {
            org.joml.Vector3dc at = ship.renderPose().position();
            System.out.printf("[world-leak]   %s at %.1f %.1f %.1f, %.0f blocks away, removed %s, mesh %s%n", ship.getUniqueId(), at.x(), at.y(), at.z(),
                    at.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ()), ship.isRemoved(), ship.getRenderData() != null);
        }
    }
}
