package com.ascension.compat.playeranimator;

import com.ascension.combat.api.client.BodyMotions;
import com.ascension.compat.playeranimator.internal.MoveAnimation;

import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point for {@code ascension-compat-playeranimator}, Tier 2 in ADR-0003, client only (ADR-0042): the player's body acts in ascension-combat's
 * ultimates and finishers. All it does is to hand Player Animator one more layer for each player, which asks ascension-combat what the body is doing.
 */
@Mod(value = AscensionCompatPlayerAnimator.MOD_ID, dist = Dist.CLIENT)
public final class AscensionCompatPlayerAnimator {

    public static final String MOD_ID = "ascension_compat_playeranimator";

    /** Above Better Combat's swings and holds, which are in the low thousands: while a move of ours runs, the body is its alone. */
    private static final int ABOVE_THE_REST = 10_000;

    private static final Logger LOGGER = LoggerFactory.getLogger(AscensionCompatPlayerAnimator.class);

    public AscensionCompatPlayerAnimator(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent event) -> {
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(ResourceLocation.fromNamespaceAndPath(MOD_ID, "moves"), ABOVE_THE_REST, MoveAnimation::new);
            BodyMotions.connect();
        });
        LOGGER.info("Ascension Compat: Player Animator loaded");
    }
}
