package com.ascension.journal;

import com.ascension.core.api.journal.Journal;
import com.ascension.journal.internal.JournalConfig;
import com.ascension.journal.internal.Keeper;
import com.ascension.journal.internal.dev.JournalChecks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Entry point for {@code ascension_journal} (ADR-0045): a server writes down how it is doing, one small compressed file for each
 * session of play, for somebody to read afterwards ({@code tools/read-journal.py}).
 *
 * <p>Needs only {@code core}, whose {@link Journal} lets the other modules tell it things without knowing it.
 */
@Mod(AscensionJournal.MOD_ID)
public final class AscensionJournal {

    public static final String MOD_ID = "ascension_journal";

    public AscensionJournal(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, JournalConfig.SPEC);
        Keeper keeper = new Keeper(FMLEnvironment.dist == Dist.DEDICATED_SERVER);
        keeper.register(NeoForge.EVENT_BUS);
        Journal.register(keeper);
        // Dormant unless its trigger file is in the game directory.
        JournalChecks.register(NeoForge.EVENT_BUS);
    }
}
