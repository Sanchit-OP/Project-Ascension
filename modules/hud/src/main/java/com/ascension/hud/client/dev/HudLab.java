package com.ascension.hud.client.dev;

import com.ascension.hud.AscensionHud;
import com.ascension.hud.client.HudFrameCost;
import com.ascension.hud.client.HudClient;
import com.ascension.hud.internal.HudConfig;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * For pictures of the HUD, in a dev client: {@code /hudlab forged}, {@code clean} and {@code plain} choose the look, {@code scale 3} sets
 * the GUI scale, {@code off} and {@code on} are the player's own switch, {@code settings} opens the settings page, {@code jump}
 * holds and lets go of the jump key, {@code cost} starts and stops a measurement.
 */
@EventBusSubscriber(modid = AscensionHud.MOD_ID, value = Dist.CLIENT)
final class HudLab {

    private static boolean measuring;

    private HudLab() {
    }

    @SubscribeEvent
    static void onRegister(RegisterClientCommandsEvent event) {
        if (FMLEnvironment.production) {
            return;
        }
        event.getDispatcher().register(Commands.literal("hudlab")
                .then(Commands.literal("scale").then(Commands.argument("scale", IntegerArgumentType.integer(1, 6)).executes(context -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.options.guiScale().set(IntegerArgumentType.getInteger(context, "scale"));
                    minecraft.resizeDisplay();
                    return 1;
                })))
                .then(enabled("off", false)).then(enabled("on", true))
                .then(Commands.literal("settings").executes(context -> {
                    ModList.get().getModContainerById(AscensionHud.MOD_ID).ifPresent(mod -> Minecraft.getInstance().setScreen(new ConfigurationScreen(mod, null)));
                    return 1;
                }))
                .then(Commands.literal("jump").executes(context -> {
                    Minecraft.getInstance().options.keyJump.setDown(!Minecraft.getInstance().options.keyJump.isDown());
                    return 1;
                }))
                .then(look("plain")).then(look("forged")).then(look("clean"))
                .then(Commands.literal("cost").executes(context -> {
                    if (measuring) {
                        System.out.println("[hud-cost] " + HudFrameCost.stop());
                    } else {
                        HudFrameCost.start();
                    }
                    measuring = !measuring;
                    return 1;
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> enabled(String name, boolean on) {
        return Commands.literal(name).executes(context -> {
            HudConfig.INSTANCE.enabled.set(on);
            return 1;
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> look(String name) {
        return Commands.literal(name).executes(context -> {
            HudClient.tryOn(name);
            return 1;
        });
    }
}
