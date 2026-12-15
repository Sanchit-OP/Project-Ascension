package com.ascension.compat.curios.internal;

import com.ascension.combat.api.rune.DoubleJumpGuards;
import net.minecraft.world.entity.player.Player;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Wings and gliders worn in any Curios slot stop the Cloudstep double jump (Sanchit, 2026-12-15: "block with elytra and
 * paragliders"): a jump press in the air is theirs. Icarus' wings sit in the {@code back} slot, which neither a tag on the
 * main hand nor the chest slot can see, so this looks through every slot of the curio inventory for an item in
 * {@code #ascension_combat:blocks_double_jump} (this jar adds Icarus' wings to that tag, as optional data).
 *
 * <p>Runs on a key press on the client and once on the server per double jump, never every tick, and holds nothing.
 */
public final class WingsGuard implements DoubleJumpGuards.Guard {

    @Override
    public boolean blocks(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> stack.is(DoubleJumpGuards.BLOCKING)))
                .isPresent();
    }
}
