package com.ascension.journal.internal;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/** {@code ascension_journal-common.toml}. Read once, when a server starts. */
public final class JournalConfig {

    public static final JournalConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    static {
        Pair<JournalConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(JournalConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    final ModConfigSpec.BooleanValue enabled;
    final ModConfigSpec.BooleanValue inSinglePlayer;
    final ModConfigSpec.IntValue keepFiles;
    final ModConfigSpec.IntValue keepMegabytes;
    final ModConfigSpec.IntValue fileMegabytes;
    final ModConfigSpec.IntValue pauseMillis;
    final ModConfigSpec.IntValue lookEveryMillis;

    private JournalConfig(ModConfigSpec.Builder builder) {
        enabled = builder.comment(
                "Keep a journal of each session of play in logs/ascension-journal: how fast the server ran, what the slow",
                "moments were busy with, each error once, how the players' connections held up, and what they did.",
                "The files stay on this computer. They hold player names and places, but no IP address, uuid, token or chat.",
                "tools/read-journal.py turns one into a page.")
                .define("enabled", true);
        inSinglePlayer = builder.comment("Also in a single-player world or one opened to friends from the game. A dedicated server does not need this.")
                .define("inSinglePlayer", false);
        keepFiles = builder.comment("How many journals are kept. The oldest go first.").defineInRange("keepFiles", 60, 1, 10000);
        keepMegabytes = builder.comment("How much room all of them together may take, in megabytes. The oldest go first.").defineInRange("keepMegabytes", 64, 1, 100000);
        fileMegabytes = builder.comment("A journal that grows beyond this many megabytes goes on in a second file.").defineInRange("fileMegabytes", 8, 1, 1000);
        pauseMillis = builder.comment("A tick that takes this long is written down by itself, with what the server was doing. A tick should take 50 at most.")
                .defineInRange("pauseMillis", 150, 60, 60000);
        lookEveryMillis = builder.comment("How often to look at what the server is busy with, for the list of what takes its time. 0 never looks.")
                .defineInRange("lookEveryMillis", 500, 0, 60000);
    }
}
