package com.ascension.combat.internal.ultimate;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /ascension ultimate fill [players]} (permission 2) fills the ultimate and ends its rest, to try one out without eighty seconds of fighting. It does
 * not unlock it: whoever has not reached the milestone, or has no rune path, is told so.
 */
final class UltimateCommands {

    private static final SimpleCommandExceptionType SWITCHED_OFF =
            new SimpleCommandExceptionType(Component.literal("Ultimates are switched off in this server's config"));

    private UltimateCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ascension").then(Commands.literal("ultimate").requires(source -> source.hasPermission(2))
                .then(Commands.literal("fill")
                        .executes(ctx -> fill(ctx.getSource(), List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> fill(ctx.getSource(), EntityArgument.getPlayers(ctx, "players")))))));
    }

    private static int fill(CommandSourceStack source, Collection<ServerPlayer> players) throws CommandSyntaxException {
        if (!UltimateConfig.ENABLED.get()) {
            throw SWITCHED_OFF.create();
        }
        for (ServerPlayer player : players) {
            Ultimates.fill(player);
            String refusal = Ultimates.refusal(player);
            MutableComponent text = Component.literal("Ultimate full: ").append(player.getDisplayName());
            if (refusal != null) {
                text.append(". ").append(Component.translatable("message.ascension_combat.ultimate." + refusal));
            }
            source.sendSuccess(() -> text, true);
        }
        return players.size();
    }
}
