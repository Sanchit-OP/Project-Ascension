package com.ascension.combat.api.rune;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * When a double jump (the Cloudstep rune) must not happen: pressing jump in the air already does something else.
 *
 * <p>An elytra, a pair of wings and a paraglider all start on a jump press in mid-air, so a double jump on the same press
 * would do two things. Cloudstep is blocked while the player is gliding or flying, wears something that would glide
 * ({@code ItemStack#canElytraFly}), or holds or wears an item in {@link #BLOCKING}. Another mod's gliders join the tag
 * from a compat jar (Paragliders' gliders from {@code ascension-compat-paraglider}, Icarus' wings from
 * {@code ascension-compat-curios}), and a place no tag can see (a slot only that mod reads) is a {@link Guard}
 * registered once at startup (ADR-0003 rule 3), with no change to this module and no dependency on that mod.
 *
 * <p>Asked on the client, to decide whether to jump at all, and on the server, which has the last word. Holds
 * guards only, never a player or a stack (ADR-0007 rule 1); keep a guard cheap, it runs on a key press and not every tick.
 */
public final class DoubleJumpGuards {

    /** Items that stop a double jump while held in either hand. Compat jars add to it; it is data. */
    public static final TagKey<Item> BLOCKING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("ascension_combat", "blocks_double_jump"));

    /** One more reason, from a mod, not to double jump. */
    @FunctionalInterface
    public interface Guard {
        boolean blocks(Player player);
    }

    private static final List<Guard> GUARDS = new CopyOnWriteArrayList<>();

    private DoubleJumpGuards() {
    }

    public static void register(Guard guard) {
        GUARDS.add(guard);
    }

    /** Whether {@code player} should not double jump right now because a jump press would start something else. */
    public static boolean blocked(Player player) {
        if (player.isFallFlying() || player.getAbilities().flying
                || player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player)
                || player.getMainHandItem().is(BLOCKING) || player.getOffhandItem().is(BLOCKING)) {
            return true;
        }
        for (Guard guard : GUARDS) {
            if (guard.blocks(player)) {
                return true;
            }
        }
        return false;
    }
}
