package com.ascension.compat.sable.mixin;

import com.ascension.compat.sable.internal.ShipBerths;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets somebody who logged out aboard a ship log in aboard it, on any world (ADR-0040).
 *
 * <p>The game reads a player's saved data while they still stand on the Overworld and moves them to their own world afterwards. Sable
 * looks up their place aboard in between, in the list of the world they are on, so it found nothing for a ship in space or on the Moon, or
 * worse, an old place aboard a ship on Earth: those coordinates, taken in space, lie inside Earth, and the player fell down to it.
 * Here they are put on their own world first. Only for a player who is logging in (no connection yet) with a place aboard to look up.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "load", at = @At("HEAD"))
    private void ascension$onTheirOwnWorldFirst(CompoundTag saved, CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer player) || player.connection != null) {
            return;
        }
        ShipBerths.beforeLoad(player, saved);
        if (!saved.contains("LoginPoint")) {
            return;
        }
        DimensionType.parseLegacy(new Dynamic<>(NbtOps.INSTANCE, saved.get("Dimension"))).result().ifPresent(world -> {
            ServerLevel level = player.server.getLevel(world);
            if (level != null) {
                player.setServerLevel(level);
            }
        });
    }
}
