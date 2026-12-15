package com.ascension.compat.create.internal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.foundation.utility.CreatePaths;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The starter ship's blueprint as a Create schematic, handed out by a quest reward (Sanchit, 2026-12-15: "we already made a ship, just
 * use its schematic and give the player that schematic unlocked through the quest").
 *
 * <p>Create reads a schematic from two different places, and a schematic item names only a file and an owner. The client's hologram (the
 * ghost of the ship when the item is held) reads {@code schematics/<file>}; the server (a Schematicannon, and the size written into the
 * item) reads {@code schematics/uploaded/<owner>/<file>}. So there is one fixed owner, {@link #OWNER}, whose folder holds the ship on every
 * server, and the same file sits in the client's own {@code schematics} folder. Both are written from the jar's copy at startup
 * ({@link #install}), only when they differ, so a new build of the ship replaces the old one and nothing has to be shipped beside the pack.
 *
 * <p>The quest book's reward is a command, {@code /ascension starter_ship <player>} (FTB Quests runs it as the server), because the item
 * needs the ship's size written into it and only Create can do that. Holds no player or level: both are arguments.
 */
public final class StarterShip {

    /** The file's name in Create's schematics folders. */
    public static final String FILE = "starter-spaceship.nbt";

    /** The one folder under {@code schematics/uploaded} that holds our schematics, so no player's own upload can collide with it. */
    public static final String OWNER = "ascension";

    private static final String RESOURCE = "/data/ascension_compat_create/schematics/" + FILE;

    private static final Logger LOGGER = LoggerFactory.getLogger(StarterShip.class);

    private StarterShip() {
    }

    /**
     * Puts the ship's file where Create looks for it: the uploaded folder (server, and a single-player world's server) and, on a client,
     * the player's own schematics folder. Never throws: a file that cannot be written is logged and the quest's command says so when it is run.
     */
    public static void install() {
        byte[] bytes;
        try (InputStream in = StarterShip.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                LOGGER.warn("Starter ship: the schematic is missing from the jar ({})", RESOURCE);
                return;
            }
            bytes = in.readAllBytes();
        } catch (IOException e) {
            LOGGER.warn("Starter ship: could not read the schematic from the jar", e);
            return;
        }
        write(CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve(OWNER).resolve(FILE), bytes);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            write(CreatePaths.SCHEMATICS_DIR.resolve(FILE), bytes);
        }
    }

    private static void write(Path target, byte[] bytes) {
        try {
            if (Files.isRegularFile(target) && Arrays.equals(Files.readAllBytes(target), bytes)) {
                return;
            }
            Files.createDirectories(target.getParent());
            Path part = target.resolveSibling(target.getFileName() + ".part");
            Files.write(part, bytes);
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Starter ship: wrote {}", target);
        } catch (IOException e) {
            LOGGER.warn("Starter ship: could not write {}", target, e);
        }
    }

    /** A Create schematic item for the ship, with its size written in; empty if the file could not be read. */
    public static ItemStack schematic(net.minecraft.world.level.Level level) {
        install();
        ItemStack stack = SchematicItem.create(level, FILE, OWNER);
        return stack.has(com.simibubi.create.AllDataComponents.SCHEMATIC_BOUNDS) ? stack : ItemStack.EMPTY;
    }

    /** Gives {@code player} the schematic, into the inventory or at their feet if it is full. */
    public static boolean give(ServerPlayer player) {
        ItemStack stack = schematic(player.level());
        if (stack.isEmpty()) {
            return false;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        return true;
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ascension")
                .then(Commands.literal("starter_ship")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> run(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> run(context, EntityArgument.getPlayer(context, "player"))))));
    }

    private static int run(CommandContext<CommandSourceStack> context, ServerPlayer player) throws CommandSyntaxException {
        if (!give(player)) {
            context.getSource().sendFailure(Component.literal("The starter ship's schematic could not be made; see the log."));
            return 0;
        }
        player.displayClientMessage(Component.translatable("message.ascension_compat_create.starter_ship"), false);
        context.getSource().sendSuccess(() -> Component.literal("Gave the starter ship's schematic to " + player.getGameProfile().getName()), true);
        return 1;
    }
}
