package com.ascension.startscreens;

import com.ascension.startscreens.client.StartScreens;
import com.ascension.startscreens.client.dev.StartScreenChecks;
import com.ascension.startscreens.internal.StartScreensConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Entry point for {@code ascension_startscreens} (ADR-0037): First Light, from the second part of loading to the pause
 * menu. Client only. The very first window opens before any mod exists and is its own jar, {@code ascension_firstwindow}.
 */
@Mod(value = AscensionStartScreens.MOD_ID, dist = Dist.CLIENT)
public final class AscensionStartScreens {
    public static final String MOD_ID = "ascension_startscreens";

    public AscensionStartScreens(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, StartScreensConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        StartScreens.register(NeoForge.EVENT_BUS);
        StartScreenChecks.register(NeoForge.EVENT_BUS);
    }
}
