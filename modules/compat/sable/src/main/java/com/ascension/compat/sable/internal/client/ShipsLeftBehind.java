package com.ascension.compat.sable.internal.client;

import com.ascension.compat.sable.AscensionCompatSable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * When the client drops a world, its copies of the ships there are marked removed, which Sable does for a single ship going out of
 * sight but not for all of them at once when the player changes world.
 *
 * <p>Create Aeronautics 1.3.2 keeps a list of every ship it has drawn and strikes off only the ones marked removed, so without this
 * a parked ship left behind held its whole world in memory, about 80 MB, until the game was closed (performance-log.md, 2026-12-23).
 *
 * <p>Only the client's picture of the ship is touched. The ship itself lives on the server, which is not told, and the client builds
 * a new picture of it when the player comes back.
 */
@EventBusSubscriber(modid = AscensionCompatSable.MOD_ID, value = Dist.CLIENT)
public final class ShipsLeftBehind {

    private ShipsLeftBehind() {
    }

    /** Last, so that whoever else listens still finds the ships as they were. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUnload(LevelEvent.Unload event) {
        // In single-player the server's own worlds unload through the same event: those ships are the real ones, never touched here.
        if (!(event.getLevel() instanceof ClientLevel level)) {
            return;
        }
        ClientSubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships != null) {
            ships.getAllSubLevels().forEach(ClientSubLevel::markRemoved);
        }
    }
}
