package com.ascension.combat.internal.dev;

import com.ascension.combat.internal.mechanics.Dash;
import com.ascension.combat.internal.net.DashPayload;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Another player for the films, with nobody at the keyboard: the server ticks them as it ticks anybody, and the filming client sees them as it would see a
 * friend. Development only; there is one at most, and {@link #leave} lets go of it.
 */
public final class StandIn {

    private static ServerPlayer player;
    private static FakeConnection connection;
    private static Vec3 at = Vec3.ZERO;
    private static float yaw;
    private static DashPayload dash;
    private static int dashed;
    private static boolean listening;

    private StandIn() {
    }

    public static ServerPlayer join(ServerLevel level, String name) {
        if (player == null) {
            GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name);
            connection = new FakeConnection();
            player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
            level.getServer().getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
            player.setGameMode(GameType.SURVIVAL);
        }
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(StandIn::tick);
        }
        return player;
    }

    public static ServerPlayer player() {
        return player;
    }

    public static void put(Vec3 to, float faces) {
        at = to;
        yaw = faces;
        dash = null;
        player.teleportTo(player.serverLevel(), to.x, to.y, to.z, faces, 0.0f);
    }

    public static void leave() {
        if (player != null) {
            player.getServer().getPlayerList().remove(player);
        }
        player = null;
        connection = null;
        dash = null;
    }

    private static void tick(ServerTickEvent.Post event) {
        if (player == null) {
            return;
        }
        // What a client does with a dash, since there is none.
        List<DashPayload> asked = connection.sent(DashPayload.class);
        if (!asked.isEmpty()) {
            dash = asked.getLast();
            dashed = 0;
        }
        connection.forget();
        if (dash != null && dash.playerId() == player.getId() && dashed < Dash.TICKS) {
            at = at.add(Vec3.directionFromRotation(0.0f, dash.yaw()).scale(dash.blocks() * Dash.share(dashed++)));
        }
        if (dash == null && player.position().distanceToSqr(at) > 0.04) { // the server has put them somewhere else
            at = player.position();
            yaw = player.getYRot();
        }
        player.doTick();
        player.absMoveTo(at.x, at.y, at.z, yaw, 0.0f);
        player.setYHeadRot(yaw);
        player.setOnGround(true);
        player.serverLevel().getChunkSource().move(player);
    }
}
