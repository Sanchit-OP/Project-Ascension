package com.ascension.hud.client;

import com.ascension.hud.AscensionHud;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** The client's own entry point: gives the mod its settings page in the list of mods, so that a look is chosen in the game. */
@Mod(value = AscensionHud.MOD_ID, dist = Dist.CLIENT)
public final class HudSettings {

    public HudSettings(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
