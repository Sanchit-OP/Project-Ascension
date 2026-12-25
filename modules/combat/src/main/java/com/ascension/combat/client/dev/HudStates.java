package com.ascension.combat.client.dev;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.client.ClientGrowth;
import com.ascension.combat.client.hud.ClientRuneHud;
import com.ascension.combat.client.ultimate.ClientUltimate;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.AbilityKey;
import com.ascension.combat.internal.net.UltimateStatusPayload;
import com.ascension.combat.internal.rune.hud.RuneHudEntry;
import com.ascension.combat.internal.rune.hud.RuneHudEntry.Kind;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemCooldowns;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * For pictures of the HUD: in a dev client {@code /hudstate runes} shows runes in every state and a bow that rests, {@code /hudstate ultimate 40} a ring that full (100 is ready,
 * -40 rests for so many seconds), {@code /hudstate points 5} free skill points, {@code /hudstate none} neither. Only this client's copy is changed; the server's next word puts it right.
 */
@EventBusSubscriber(modid = AscensionCombat.MOD_ID, value = Dist.CLIENT)
final class HudStates {

    private HudStates() {
    }

    @SubscribeEvent
    static void onRegister(RegisterClientCommandsEvent event) {
        if (FMLEnvironment.production) {
            return;
        }
        event.getDispatcher().register(Commands.literal("hudstate")
                .then(Commands.literal("runes").executes(context -> {
                    long now = Minecraft.getInstance().level.getGameTime();
                    ClientRuneHud.clear();
                    ClientRuneHud.update(List.of(rune("conquerors_resolve", 0, Kind.STACKS, 12, 12, 0), rune("momentum", 1, Kind.STACKS, 3, 5, 0),
                            rune("second_wind", 2, Kind.COOLDOWN, 0, 0, now + 170), rune("riposte", 3, Kind.WINDOW, 0, 0, now + 90)), now - 30);
                    ClientAbilityCooldowns.update(AbilityKey.GALEFORCE, now + 170, 300);
                    return 1;
                }))
                .then(Commands.literal("ultimate").then(Commands.argument("percent", IntegerArgumentType.integer(-300, 100)).executes(context -> {
                    int percent = IntegerArgumentType.getInteger(context, "percent");
                    ClientUltimate.accept(new UltimateStatusPayload(Math.max(0, percent) * 16, Math.max(0, -percent) * 20, false, 0));
                    return 1;
                })))
                .then(Commands.literal("worn").executes(context -> {
                    ItemCooldowns rests = Minecraft.getInstance().player.getCooldowns();
                    rests.addCooldown(CombatContent.GARGOYLE_STONEPLATE.get(), 700);
                    rests.addCooldown(CombatContent.ROCKETBELT.get(), 140);
                    return 1;
                }))
                .then(Commands.literal("owed").then(Commands.argument("health", IntegerArgumentType.integer(1, 60)).executes(context -> {
                    long now = Minecraft.getInstance().level.getGameTime();
                    ClientRuneHud.clear();
                    ClientRuneHud.update(List.of(rune("not_yet", 0, Kind.STACKS, IntegerArgumentType.getInteger(context, "health"), 60, 0)), now);
                    return 1;
                })))
                .then(Commands.literal("points").then(Commands.argument("points", IntegerArgumentType.integer(0, 41)).executes(context -> {
                    points(IntegerArgumentType.getInteger(context, "points"));
                    return 1;
                })))
                .then(Commands.literal("none").executes(context -> {
                    ClientRuneHud.clear();
                    ClientUltimate.clear();
                    return 1;
                })));
    }

    private static void points(int free) {
        try {
            Field known = ClientGrowth.class.getDeclaredField("snapshot");
            known.setAccessible(true);
            known.set(null, new ClientGrowth.Snapshot(List.of(), List.of(), free, 0));
        } catch (ReflectiveOperationException e) {
            System.out.println("[hudstate] " + e);
        }
    }

    private static RuneHudEntry rune(String name, int path, Kind kind, int value, int max, long end) {
        return new RuneHudEntry(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, name), path, kind, value, max, end);
    }
}
