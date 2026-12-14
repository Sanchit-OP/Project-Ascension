package com.ascension.combat.internal.dev;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Dev-only server commands for filming the trailer (plans/trailer), registered only outside production, so they exist in
 * {@code runDevServer} and {@code runDevClient} and never in a shipped jar.
 *
 * <ul>
 *   <li>{@code /ascension trailer emerge X Y Z}: a Warden spawned the way a sculk shrieker summons one
 *       ({@link MobSpawnType#TRIGGERED}), so it plays its rise out of the ground; vanilla's {@code /summon} cannot.</li>
 * </ul>
 */
public final class TrailerCommands {
    private TrailerCommands() {
    }

    public static void register(IEventBus gameBus) {
        if (FMLEnvironment.production) {
            return;
        }
        gameBus.addListener(TrailerCommands::onRegister);
    }

    private static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ascension")
                .then(Commands.literal("trailer")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("emerge")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> emerge(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))));
    }

    private static int emerge(CommandSourceStack source, BlockPos pos) {
        var warden = EntityType.WARDEN.spawn(source.getLevel(), pos, MobSpawnType.TRIGGERED);
        if (warden == null) {
            source.sendFailure(Component.literal("No Warden spawned at " + pos.toShortString()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A Warden rises at " + pos.toShortString()), true);
        return 1;
    }
}
