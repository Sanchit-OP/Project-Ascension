package com.ascension.combat.client.dev;

import com.ascension.combat.AscensionCombat;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayDeque;
import java.util.Arrays;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * For films of a weapon in use: in a dev client {@code /blows 10 22 34} strikes at whatever is in front so many ticks from now, as a left click does, and
 * {@code /blows own|back|front} says from where the player is seen. The shader lab's plans can type both ({@code ccmd}).
 */
@EventBusSubscriber(modid = AscensionCombat.MOD_ID, value = Dist.CLIENT)
final class Blows {

    private static final ArrayDeque<Integer> DUE = new ArrayDeque<>();
    private static int tick;

    private Blows() {
    }

    @SubscribeEvent
    static void onRegister(RegisterClientCommandsEvent event) {
        if (!FMLEnvironment.production) {
            event.getDispatcher().register(Commands.literal("blows").then(Commands.argument("what", StringArgumentType.greedyString()).executes(context -> {
                String what = StringArgumentType.getString(context, "what");
                switch (what) {
                    case "own" -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
                    case "back" -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    case "front" -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    default -> Arrays.stream(what.split("\\s+")).map(Integer::parseInt).forEach(after -> DUE.add(tick + after));
                }
                return 1;
            })));
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        tick++;
        Minecraft mc = Minecraft.getInstance();
        while (!DUE.isEmpty() && DUE.peek() <= tick) {
            DUE.poll();
            if (mc.player != null && mc.gameMode != null) {
                boolean met = mc.hitResult instanceof EntityHitResult;
                System.out.println("[blows] at " + (met ? ((EntityHitResult) mc.hitResult).getEntity().getName().getString() : "nothing"));
                if (met) {
                    mc.gameMode.attack(mc.player, ((EntityHitResult) mc.hitResult).getEntity());
                }
                mc.player.swing(InteractionHand.MAIN_HAND);
            }
        }
    }
}
