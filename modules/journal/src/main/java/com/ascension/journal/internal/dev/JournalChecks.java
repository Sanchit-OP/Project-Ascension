package com.ascension.journal.internal.dev;

import com.ascension.core.api.journal.Journal;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A bad evening in two and a half minutes, for a dedicated server: two stand-in players, ticks that are held up in four different
 * ways, a complaint made five hundred times, an error with an address and a token in it, a boss, a death, a journey and a
 * disconnect. What the journal made of it is then read with {@code tools/read-journal.py}.
 *
 * <p>Does nothing unless {@code journal-checks.run} lies in the server's folder. If it says {@code kill}, the program ends in the
 * middle of a tick without being asked, as if somebody had pulled the plug; otherwise the server is stopped.
 */
public final class JournalChecks {

    private static final Logger LOGGER = LoggerFactory.getLogger("JournalChecks");
    private static final String TRIGGER = "journal-checks.run";

    @Nullable
    private static String how;
    private static int age;
    private static UUID first = UUID.randomUUID();
    private static UUID second = UUID.randomUUID();
    @Nullable
    private static UUID warden;

    private JournalChecks() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(JournalChecks::onStarted);
        bus.addListener(JournalChecks::onTick);
    }

    private static void onStarted(ServerStartedEvent event) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        try {
            if (event.getServer().isDedicatedServer() && Files.exists(trigger)) {
                how = Files.readString(trigger).strip();
                Files.delete(trigger);
                age = 0;
            }
        } catch (IOException unreadable) {
            LOGGER.warn("Could not read {}", trigger, unreadable);
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (how == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        age++;
        switch (age) {
            case 40 -> first = join(server, "Stand_In_One");
            case 60 -> second = join(server, "Stand_In_Two");
            case 200 -> busy(400);
            case 260 -> server.execute(() -> busy(320));
            case 320 -> makeLand(server);
            case 380 -> System.gc();
            case 440 -> complain();
            case 500 -> {
                ServerPlayer player = server.getPlayerList().getPlayer(first);
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "journal note it lagged here, twice");
            }
            case 520 -> fight(server, false);
            case 580 -> fight(server, true);
            case 640 -> {
                ServerPlayer player = server.getPlayerList().getPlayer(second);
                player.teleportTo(server.getLevel(Level.NETHER), 0.5, 90, 0.5, 0, 0);
            }
            case 900 -> server.getPlayerList().getPlayer(first).kill();
            case 940 -> Journal.entry(Journal.Mark.GUARD, "crossing_parked").put("world", "minecraft:overworld").put("to", "ascension_worlds:space")
                    .put("why", "a check said so").write();
            case 1600 -> {
                ServerPlayer player = server.getPlayerList().getPlayer(second);
                player.connection.disconnect(Component.translatable("disconnect.timeout"));
                player.connection.getConnection().handleDisconnection();
            }
            case 2920 -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "journal");
            case 3000 -> {
                if (how.equals("kill")) {
                    LOGGER.info("Pulling the plug");
                    Runtime.getRuntime().halt(9);
                } else if (how.equals("crash")) {
                    how = null;
                    throw new IllegalStateException("The journal's check crashes the server on purpose");
                } else {
                    how = null;
                    server.halt(false);
                }
            }
            default -> {
            }
        }
    }

    private static UUID join(MinecraftServer server, String name) {
        GameProfile profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new StandInConnection(), player, CommonListenerCookie.createInitial(profile, false));
        return player.getUUID();
    }

    /** Stands in for a mod that takes too long. */
    private static void busy(long millis) {
        long until = System.nanoTime() + millis * 1_000_000L;
        long sum = 0;
        while (System.nanoTime() < until) {
            sum += System.nanoTime() % 7;
        }
        LOGGER.debug("{}", sum);
    }

    /** Asks for land nobody has seen, and waits for it, as a careless command or mod does. */
    private static void makeLand(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int far = 6000 + (int) (System.nanoTime() % 1000) * 16;
        for (int i = 0; i < 3; i++) {
            level.getChunk(far / 16 + i, 100);
        }
        LOGGER.debug("{}", level.getHeight(Heightmap.Types.WORLD_SURFACE, far, 1600));
    }

    private static void complain() {
        for (int i = 0; i < 500; i++) {
            LOGGER.warn("Could not find the model of thing {}", i % 7);
        }
        for (int i = 0; i < 30; i++) {
            LOGGER.warn("Nothing at x=" + i + " y=64");
        }
        LOGGER.error("Lost connection to Friend/203.0.113.7:25565 (" + new UUID(System.nanoTime(), 5) + "), token=eyJhbGciOiJIUzI1NiJ9.abc123",
                new IllegalStateException("could not send to /203.0.113.7:25565",
                        new IOException("reading " + "C:\\Users\\somebody\\server\\world\\level.dat")));
    }

    private static void fight(MinecraftServer server, boolean end) {
        ServerPlayer player = server.getPlayerList().getPlayer(first);
        ServerLevel level = player.serverLevel();
        if (!end) {
            BlockPos at = player.blockPosition().offset(3, 0, 0);
            Warden boss = EntityType.WARDEN.spawn(level, at, MobSpawnType.COMMAND);
            if (boss != null) {
                boss.setNoAi(true);
                warden = boss.getUUID();
                boss.hurt(level.damageSources().playerAttack(player), 20);
            }
        } else if (warden != null && level.getEntity(warden) instanceof Warden boss) {
            boss.hurt(level.damageSources().playerAttack(player), 100000);
            if (boss.isAlive()) {
                boss.setHealth(1);
                boss.invulnerableTime = 0;
                boss.hurt(level.damageSources().playerAttack(player), 100000);
            }
        }
    }
}
