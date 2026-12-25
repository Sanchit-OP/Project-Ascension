package com.ascension.worlds.client;

import com.ascension.core.api.client.HudRegistry;
import com.ascension.worlds.AscensionWorlds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Gives the HUD the pilot's chart ({@link SpaceChartElement}) and the name of the world one looks at ({@link SpaceNames}), and drops what it
 * copied when the client leaves a world. If no HUD host is installed the chart is simply not drawn: it is an aid, with no plain fallback.
 */
@EventBusSubscriber(modid = AscensionWorlds.MOD_ID, value = Dist.CLIENT)
final class SpaceChartClient {

    private static final SpaceChartElement CHART = new SpaceChartElement();

    private SpaceChartClient() {
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionWorlds.MOD_ID, "space_chart"), CHART);
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionWorlds.MOD_ID, "space_names"), SpaceNames.INSTANCE);
    }

    /** The copied worlds are numbers only, but they belong to the world just left: the next join reads its own registry. */
    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CHART.clear();
    }
}
