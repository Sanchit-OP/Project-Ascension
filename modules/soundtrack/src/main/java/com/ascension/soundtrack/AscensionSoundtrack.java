package com.ascension.soundtrack;

import com.ascension.soundtrack.client.MusicRules;
import com.ascension.soundtrack.client.MusicSelector;
import com.ascension.soundtrack.client.WardenWatch;
import com.ascension.soundtrack.client.dev.SoundtrackChecks;
import com.ascension.soundtrack.internal.SoundtrackConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for {@code ascension_soundtrack} (ADR-0034).
 *
 * <p>Holds the game's music and decides when each track plays. Client only: a dedicated server never
 * constructs this class. It depends on no other Ascension module; the rules are a client resource,
 * {@code assets/ascension_soundtrack/music_rules.json}, and anything without a rule keeps vanilla's music.
 */
@Mod(value = AscensionSoundtrack.MOD_ID, dist = Dist.CLIENT)
public final class AscensionSoundtrack {

    public static final String MOD_ID = "ascension_soundtrack";

    private static final Logger LOGGER = LoggerFactory.getLogger(AscensionSoundtrack.class);

    public AscensionSoundtrack(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SoundtrackConfig.SPEC);
        modBus.addListener(MusicRules::registerReloadListener);
        IEventBus gameBus = NeoForge.EVENT_BUS;
        MusicSelector.register(gameBus);
        WardenWatch.register(gameBus);
        SoundtrackChecks.register(gameBus);
        LOGGER.info("Ascension Soundtrack loaded ({})", container.getModInfo().getVersion());
    }
}
