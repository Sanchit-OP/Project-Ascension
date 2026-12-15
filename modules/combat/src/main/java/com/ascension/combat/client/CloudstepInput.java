package com.ascension.combat.client;

import com.ascension.combat.api.rune.DoubleJumpGuards;
import com.ascension.combat.internal.net.DoubleJumpPayload;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.Runes;
import com.ascension.combat.internal.rune.aetherwright.CloudstepEffects;
import com.ascension.combat.internal.rune.aetherwright.JumpPhysics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The client half of Cloudstep: the second jump. Pressing jump (a fresh press, not holding it) while in the air, with the rune on
 * the page and nothing that takes the press already ({@link DoubleJumpGuards}), gives the player the same push a jump from the
 * ground gives, at once, and tells the server in one packet so it can keep score ({@link CloudstepEffects#jump}).
 *
 * <p>The push is given here and not by the server because a player's movement is the client's: waiting for the server would
 * make the jump lag by the connection's delay and then land twice. Once per airtime; touching the ground, water, a ladder, a
 * vehicle or flight gives it back.
 *
 * <p>When a press counts is {@link CloudstepPress}'s: the press that leaves the ground is the ground jump and never the extra one
 * (the first version spent the extra jump on it). Plain flags, no player or level held (ADR-0007). Does nothing on a tick when the
 * player is on the ground or has not pressed.
 */
public final class CloudstepInput {

    private static final CloudstepPress PRESS = new CloudstepPress();

    private CloudstepInput() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(CloudstepInput::onClientTick);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) {
            PRESS.reset();
            return;
        }

        boolean grounded = player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable() || player.isPassenger()
                || player.getAbilities().flying || player.isFallFlying() || player.isSpectator();
        if (!PRESS.tick(player.input.jumping, grounded)) {
            return;
        }
        if (client.screen != null || !ClientRunePageCache.page().runes().contains(CloudstepEffects.ID) || DoubleJumpGuards.blocked(player)) {
            return;
        }

        PRESS.spend();
        Vec3 motion = player.getDeltaMovement();
        RuneDefinition rune = Runes.registry(player).get(CloudstepEffects.ID);
        double blocks = rune == null ? 3.0 : rune.value("double_jump_blocks", 3.0);
        player.setDeltaMovement(motion.x, JumpPhysics.pushToClear(blocks) + player.getJumpBoostPower(), motion.z);
        PacketDistributor.sendToServer(new DoubleJumpPayload());
    }
}
