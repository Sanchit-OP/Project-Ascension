package com.ascension.compat.sable.internal.client.dev;

import com.ascension.compat.sable.internal.SeatChecks;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.Locale;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The client's side of {@link SeatChecks}: joins the server on this machine from the title screen, prints a line whenever what this client believes about its own seat changes, and does what the
 * server's {@code [seat-checks]} chat lines ask: look and answer, pull the lever before the seat, log out and in again, quit. Its own
 * {@code seat-checks.txt} may say {@code stall=4000} (stand still that many milliseconds in every new world) and {@code server=host:port}.
 */
public final class SeatEyes {

    private static String last = "";
    private static int ticks;
    private static BlockPos look;
    private static ServerData again;
    private static int goBackIn = -1;
    private static boolean leave;
    private static boolean bye;
    private static int stall;
    private static String address;
    private static ClientLevel stalledIn;

    private SeatEyes() {
    }

    public static void register(IEventBus gameBus, Properties said) {
        stall = Integer.parseInt(said.getProperty("stall", "0").trim());
        address = said.getProperty("server", "127.0.0.1:25565").trim();
        gameBus.addListener(SeatEyes::onChat);
        gameBus.addListener(SeatEyes::onTick);
    }

    private static void onChat(ClientChatReceivedEvent.System event) {
        String said = event.getMessage().getString();
        if (!said.startsWith(SeatChecks.TAG)) {
            return;
        }
        String[] words = said.substring(SeatChecks.TAG.length()).split(" ");
        switch (words[0]) {
            case "look" -> look = new BlockPos(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3]));
            case "reconnect" -> leave = true;
            case "bye" -> bye = true;
            default -> {
            }
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        note(mc);
        if (stall > 0 && mc.level != null && mc.level != stalledIn) {
            stalledIn = mc.level;
            log("standing still for " + stall + " ms, as a slow machine does in a new world");
            try {
                Thread.sleep(stall);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (mc.player == null && again == null && mc.screen != null && mc.getOverlay() == null && ticks > 60) {
            again = new ServerData("seat checks", address, ServerData.Type.OTHER);
            goBackIn = 1;
        }
        if (bye) {
            mc.stop();
        } else if (leave) {
            leave = false;
            log("logging out");
            mc.level.disconnect();
            mc.disconnect(new TitleScreen());
            goBackIn = 80;
        } else if (goBackIn >= 0 && goBackIn-- == 0) {
            log("logging in again");
            ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(again.ip), again, false, null);
        } else if (look != null && mc.player != null) {
            answer(mc, look);
            look = null;
        }
    }

    private static void note(Minecraft mc) {
        String now = mc.player == null ? "no world, screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) : mc.level.dimension().location() + ", " + riding(mc.player) + ", " + ships(mc) + " ships"
                + (mc.screen == null ? "" : ", screen " + mc.screen.getClass().getSimpleName());
        if (!now.equals(last)) {
            last = now;
            log("tick " + ticks + ": " + now + (mc.player == null ? "" : String.format(Locale.ROOT, ", at %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ())));
        }
    }

    private static String riding(Entity rider) {
        Entity vehicle = rider.getVehicle();
        return vehicle == null ? "riding nothing" : "riding " + BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()) + " #" + vehicle.getId() + " at "
                + vehicle.blockPosition().toShortString();
    }

    private static int ships(Minecraft mc) {
        ClientSubLevelContainer ships = SubLevelContainer.getContainer(mc.level);
        return ships == null ? 0 : ships.getAllSubLevels().size();
    }

    private static void answer(Minecraft mc, BlockPos seat) {
        ClientSubLevelContainer ships = SubLevelContainer.getContainer(mc.level);
        double away = Double.NaN;
        if (ships != null) {
            for (ClientSubLevel ship : ships.getAllSubLevels()) {
                double here = mc.player.position().distanceTo(ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(seat)));
                away = Double.isNaN(away) ? here : Math.min(away, here);
            }
        }
        int others = 0;
        int seated = 0;
        for (Player other : mc.level.players()) {
            if (other != mc.player) {
                others++;
                seated += other.isPassenger() ? 1 : 0;
            }
        }
        Entity vehicle = mc.player.getVehicle();
        mc.player.connection.sendCommand(String.format(Locale.ROOT, "seatcheck seated=%s near=%s others=%d/%d away=%.2f %s %s", vehicle != null && vehicle.blockPosition().equals(seat),
                away < 1.5, seated, others, away, mc.level.dimension().location(), riding(mc.player)));
        BlockPos lever = seat.north(2);
        var result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(lever), Direction.UP, lever, false));
        log("pulled the lever at " + lever.toShortString() + " (" + mc.level.getBlockState(lever).getBlock() + "): " + result);
    }

    private static void log(String message) {
        System.out.println(SeatChecks.TAG + "client " + message);
    }
}
