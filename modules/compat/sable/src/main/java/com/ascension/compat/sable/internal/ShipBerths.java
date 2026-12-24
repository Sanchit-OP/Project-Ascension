package com.ascension.compat.sable.internal;

import com.ascension.core.api.journal.Journal;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the place of everyone who logs out aboard a ship, so they log in aboard it wherever it has gone by then (ADR-0040): the ship may have
 * flown on, been put away, or been taken to another world by the others.
 *
 * <p>Sable has a list like this for each world, but it only knows a player who is touching the deck, and forgets the ship when it
 * leaves that world. So this one holds the ship, the spot on it and the world it is in now, and has Sable make its own entry for the spot there;
 * at the next login the player is handed to Sable with that entry ({@link #beforeLoad}), which loads the ship and holds them on it.
 *
 * <p>Whoever sat in a seat is sat down in it again ({@link Seating}).
 *
 * <p>If the ship is gone, a player who would come out in the open sky or in space goes to their bed instead.
 *
 * <p>Saved with the Overworld. Ids and numbers only, one entry for each player who is away; it goes when they are back.
 */
public final class ShipBerths extends SavedData {

    private static final String FILE = "ascension_ship_berths";
    /** Ground within this many blocks below is a landing, not a fall. */
    private static final int LANDING = 6;

    private record Berth(UUID ship, Vec3 spot, ResourceKey<Level> level, UUID entry, @Nullable Seat seat) {
    }

    /** Somebody who is back and whose ship is not there yet: where they came out, and the tick at which it counts as gone. */
    private record Waiting(Berth berth, Vec3 at, int until) {
    }

    private static final int PATIENCE_TICKS = 100;
    /** Empty but for the first seconds after a login; an entry goes when the ship is there, the time is up or the player has left. */
    private static final Map<UUID, Waiting> WAITING = new HashMap<>();

    private final Map<UUID, Berth> berths = new HashMap<>();

    private ShipBerths() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ShipBerths::onLoggedOut);
        gameBus.addListener(ShipBerths::onLoggedIn);
        gameBus.addListener(ShipBerths::onServerTick);
        gameBus.addListener((ServerStoppedEvent event) -> WAITING.clear());
    }

    private static ShipBerths of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ShipBerths::new, ShipBerths::load, null), FILE);
    }

    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ShipBerths all = of(player.server);
        ServerSubLevelContainer ships = SubLevelContainer.getContainer(player.serverLevel());
        if (all.berths.remove(player.getUUID()) != null) {
            all.setDirty();
        }
        if (ships == null || !player.isAlive()) {
            return;
        }
        for (ServerSubLevel part : ships.getAllSubLevels()) {
            if (ShipTransfer.aboard(part.boundingBox(), player.position())) {
                all.put(player.getUUID(), part, part.logicalPose().transformPositionInverse(player.position()), Seating.of(player));
                return;
            }
        }
    }

    private void put(UUID player, ServerSubLevel part, Vec3 spot, @Nullable Seat seat) {
        ServerLevel level = part.getLevel();
        UUID entry = SubLevelTrackingPointSavedData.getOrLoad(level).generateTrackingPoint(spot, part);
        if (entry != null) {
            berths.put(player, new Berth(part.getUniqueId(), spot, level.dimension(), entry, seat));
            setDirty();
        }
    }

    /** A part of a ship has just crossed: the places of those who are away go with it. */
    static void follow(ServerSubLevel part) {
        ShipBerths all = of(part.getLevel().getServer());
        for (Map.Entry<UUID, Berth> away : Map.copyOf(all.berths).entrySet()) {
            Berth berth = away.getValue();
            if (berth.ship().equals(part.getUniqueId()) && !berth.level().equals(part.getLevel().dimension())) {
                ServerLevel left = part.getLevel().getServer().getLevel(berth.level());
                if (left != null) {
                    SubLevelTrackingPointSavedData.getOrLoad(left).take(berth.entry(), true);
                }
                all.put(away.getKey(), part, berth.spot(), berth.seat());
            }
        }
    }

    /** Called before a player who is logging in is read from their saved data: sends them to the world their ship is in now. */
    public static void beforeLoad(ServerPlayer player, CompoundTag saved) {
        Berth berth = of(player.server).berths.get(player.getUUID());
        if (berth != null && player.server.getLevel(berth.level()) != null) {
            saved.putString("Dimension", berth.level().location().toString());
            saved.putUUID("LoginPoint", berth.entry());
        }
    }

    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ShipBerths all = of(player.server);
        Berth berth = all.berths.remove(player.getUUID());
        if (berth == null) {
            return;
        }
        all.setDirty();
        if (((PlayerFreezeExtension) player).sable$getFrozenToSubLevel() == null) {
            WAITING.put(player.getUUID(), new Waiting(berth, player.position(), player.server.getTickCount() + PATIENCE_TICKS));
        } else if (berth.seat() != null) {
            Seating.seat(player, berth.seat());
        }
    }

    /**
     * After a restart Sable may not know yet where a ship lies, and only puts the player where it was; the ship then loads around them. So nobody is
     * told their ship is gone before it has had {@link #PATIENCE_TICKS} to appear, and until then they are held where they came out.
     */
    private static void onServerTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) {
            return;
        }
        int now = event.getServer().getTickCount();
        WAITING.entrySet().removeIf(each -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(each.getKey());
            Waiting waiting = each.getValue();
            if (player == null || !player.isAlive() || !player.level().dimension().equals(waiting.berth().level())) {
                return true;
            }
            ServerSubLevelContainer ships = SubLevelContainer.getContainer(player.serverLevel());
            if (ships != null && ships.getSubLevel(waiting.berth().ship()) instanceof ServerSubLevel part) {
                put(player, player.serverLevel(), part.logicalPose().transformPosition(waiting.berth().spot()));
                Journal.entry(Journal.Mark.GUARD, "back_on_the_ship_at_login").who(player)
                        .put("waited_s", (now - waiting.until() + PATIENCE_TICKS) / 20.0).write();
                if (waiting.berth().seat() != null) {
                    Seating.seat(player, waiting.berth().seat());
                }
                return true;
            }
            if (now >= waiting.until()) {
                if (!player.isSpectator() && !standsOnSomething(player)) {
                    DimensionTransition home = player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
                    put(player, home.newLevel(), home.pos());
                    player.sendSystemMessage(Component.literal("The ship you were on is gone. You are back at your bed."));
                    Journal.entry(Journal.Mark.GUARD, "ship_gone_at_login").who(player).write();
                }
                return true;
            }
            if (now % 10 == 0) {
                put(player, player.serverLevel(), waiting.at());
            }
            return false;
        });
    }

    private static void put(ServerPlayer player, ServerLevel level, Vec3 at) {
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
    }

    private static boolean standsOnSomething(ServerPlayer player) {
        BlockPos.MutableBlockPos below = player.blockPosition().mutable();
        for (int i = 0; i <= LANDING; i++) {
            if (!player.level().getBlockState(below).getCollisionShape(player.level(), below).isEmpty() || !player.level().getFluidState(below).isEmpty()) {
                return true;
            }
            below.move(0, -1, 0);
        }
        return false;
    }

    private static ShipBerths load(CompoundTag tag, HolderLookup.Provider registries) {
        ShipBerths all = new ShipBerths();
        for (Tag each : tag.getList("berths", Tag.TAG_COMPOUND)) {
            CompoundTag berth = (CompoundTag) each;
            all.berths.put(berth.getUUID("player"), new Berth(berth.getUUID("ship"),
                    new Vec3(berth.getDouble("x"), berth.getDouble("y"), berth.getDouble("z")),
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(berth.getString("level"))), berth.getUUID("entry"),
                    berth.contains("seat") ? Seat.load(berth.getCompound("seat")) : null));
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        berths.forEach((player, berth) -> {
            CompoundTag each = new CompoundTag();
            each.putUUID("player", player);
            each.putUUID("ship", berth.ship());
            each.putDouble("x", berth.spot().x);
            each.putDouble("y", berth.spot().y);
            each.putDouble("z", berth.spot().z);
            each.putString("level", berth.level().location().toString());
            each.putUUID("entry", berth.entry());
            if (berth.seat() != null) {
                each.put("seat", berth.seat().save());
            }
            list.add(each);
        });
        tag.put("berths", list);
        return tag;
    }
}
