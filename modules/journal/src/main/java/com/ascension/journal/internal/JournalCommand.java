package com.ascension.journal.internal;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /journal note <text>}: anybody marks a moment ("it lagged here"), and the journal keeps it with the place and how the
 * server was doing. {@code /journal}, for operators: which file is being written and what that costs.
 */
final class JournalCommand {

    private static final int LONGEST = 200;
    private static final double APART = 5;
    private static final int MOST = 64;

    private JournalCommand() {
    }

    static void register(IEventBus bus, Keeper keeper) {
        Map<UUID, Double> last = new HashMap<>();
        bus.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(Commands.literal("journal")
                .executes(context -> state(context, keeper))
                .then(Commands.literal("note")
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(context -> note(context, keeper, last))))));
    }

    private static int state(CommandContext<CommandSourceStack> context, Keeper keeper) {
        if (!keeper.isOpen()) {
            context.getSource().sendFailure(Component.literal("No journal is being kept on this server."));
            return 0;
        }
        String how = context.getSource().hasPermission(2) ? " " + keeper.state() : "";
        context.getSource().sendSuccess(() -> Component.literal("A journal is being kept. Mark a moment with /journal note <what happened>." + how), false);
        return 1;
    }

    private static int note(CommandContext<CommandSourceStack> context, Keeper keeper, Map<UUID, Double> last) {
        CommandSourceStack source = context.getSource();
        if (!keeper.isOpen()) {
            source.sendFailure(Component.literal("No journal is being kept on this server."));
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player != null) {
            Double before = last.get(player.getUUID());
            if (before != null && keeper.now() - before >= 0 && keeper.now() - before < APART) {
                source.sendFailure(Component.literal("One note at a time: try again in a few seconds."));
                return 0;
            }
            if (last.size() >= MOST) {
                last.clear();
            }
            last.put(player.getUUID(), keeper.now());
        }
        String text = StringArgumentType.getString(context, "text").replaceAll("\\p{Cntrl}", " ").strip();
        keeper.note(player, text.length() > LONGEST ? text.substring(0, LONGEST) : text, source.getServer());
        source.sendSuccess(() -> Component.literal("Noted in the server's journal."), false);
        return 1;
    }
}
