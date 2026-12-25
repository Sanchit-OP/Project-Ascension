package com.ascension.combat.client.hud;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AbilityCooldownDecorator;
import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.internal.rune.vanguard.NotYetEffects;
import com.ascension.core.api.client.HealthOwed;
import com.ascension.core.api.client.HudItemRests;
import com.ascension.core.api.client.HudRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Gives the HUD combat's elements (ADR-0024). Registers through core's contract only, so combat
 * works the same whether or not a HUD host is installed.
 */
@EventBusSubscriber(modid = AscensionCombat.MOD_ID, value = Dist.CLIENT)
public final class CombatHudClient {

    /** Holds numbers and cached text only; never a player (ADR-0007). */
    private static final StatBlockElement STATS = new StatBlockElement();
    private static final RuneChipsElement RUNES = new RuneChipsElement();
    private static final SkillPointsElement POINTS = new SkillPointsElement();
    private static final WornAbilitiesElement ABILITIES = new WornAbilitiesElement();

    private CombatHudClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "stat_block"), STATS);
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "rune_chips"), RUNES);
        HudItemRests.register(new AbilityCooldownDecorator.Rests());
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "skill_points"), POINTS);
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "ultimate"), new com.ascension.combat.client.ultimate.UltimateRing());
        HudRegistry.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "abilities"), ABILITIES);
        HealthOwed.register(() -> ClientRuneHud.value(NotYetEffects.ID));
        // Dormant unless its trigger file is in the game directory.
        com.ascension.combat.client.dev.RuneHudScreenshots.register(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !Minecraft.getInstance().isPaused()) {
            ABILITIES.tick(player);
        }
    }

    /** Drop colour history when leaving a world, so the next one starts quiet. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        STATS.reset();
        RUNES.reset();
        ABILITIES.reset();
        NoKey.reset();
        ClientRuneHud.clear();
        ClientAbilityCooldowns.clear();
        com.ascension.combat.client.ultimate.ClientUltimate.clear();
    }

    /** Also fired for a change of world, where the server keeps the cooldowns running: only a death ends them. */
    @SubscribeEvent
    public static void onCloned(ClientPlayerNetworkEvent.Clone event) {
        if (event.getOldPlayer().isDeadOrDying()) {
            ClientAbilityCooldowns.clear();
        }
    }
}
