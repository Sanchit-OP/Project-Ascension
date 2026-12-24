package com.ascension.combat.internal.lingering;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.internal.rune.RuneHits;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceKeyArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * {@code /ascension lingering set <targets> <kind> [times]} (permission 2) tries a kind out. In dev runs {@code /ascension lingering onhit <kind>} gives
 * it to every hit of the player's weapon, and {@code onhit off} takes it away.
 */
final class LingeringCommands {

    /** Dev runs only: whose hits set what. */
    private static final Map<UUID, ResourceKey<LingeringKind>> ON_HIT = new HashMap<>();

    private LingeringCommands() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener((RegisterCommandsEvent event) -> {
            LiteralArgumentBuilder<CommandSourceStack> lingering = Commands.literal("lingering").requires(source -> source.hasPermission(2))
                    .then(Commands.literal("set").then(Commands.argument("targets", EntityArgument.entities())
                            .then(Commands.argument("kind", ResourceKeyArgument.key(LingeringKind.REGISTRY))
                                    .executes(ctx -> set(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), kind(ctx), 1.0f))
                                    .then(Commands.argument("times", FloatArgumentType.floatArg(0.01f, 100.0f))
                                            .executes(ctx -> set(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), kind(ctx),
                                                    FloatArgumentType.getFloat(ctx, "times")))))));
            if (!FMLEnvironment.production) {
                lingering.then(Commands.literal("onhit")
                        .then(Commands.literal("off").executes(ctx -> onHit(ctx.getSource(), null)))
                        .then(Commands.argument("kind", ResourceKeyArgument.key(LingeringKind.REGISTRY)).executes(ctx -> onHit(ctx.getSource(), kind(ctx)))));
            }
            event.getDispatcher().register(Commands.literal("ascension").then(lingering));
        });
        if (!FMLEnvironment.production) {
            gameBus.addListener((LivingDamageEvent.Post event) -> {
                if (!ON_HIT.isEmpty() && RuneHits.weaponHit(event.getSource()) && event.getSource().getEntity() instanceof LivingEntity by
                        && ON_HIT.get(by.getUUID()) instanceof ResourceKey<LingeringKind> kind) {
                    LingeringDamage.set(event.getEntity(), by, kind);
                }
            });
            gameBus.addListener((ServerStoppedEvent event) -> ON_HIT.clear());
        }
    }

    @SuppressWarnings("unchecked") // the argument was read as a key of this registry
    private static ResourceKey<LingeringKind> kind(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        return ctx.getArgument("kind", ResourceKey.class);
    }

    private static int set(CommandSourceStack source, Collection<? extends Entity> targets, ResourceKey<LingeringKind> kind, float times) {
        int set = 0;
        for (Entity target : targets) {
            if (target instanceof LivingEntity living && LingeringDamage.set(living, source.getEntity() instanceof LivingEntity by ? by : null, kind, times)) {
                set++;
            }
        }
        int done = set;
        source.sendSuccess(() -> Component.literal(kind.location() + " on " + done), false);
        return set;
    }

    private static int onHit(CommandSourceStack source, ResourceKey<LingeringKind> kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        UUID player = source.getPlayerOrException().getUUID();
        if (kind == null) {
            ON_HIT.remove(player);
        } else {
            ON_HIT.put(player, kind);
        }
        source.sendSuccess(() -> Component.literal("your hits: " + (kind == null ? "nothing" : kind.location())), false);
        return 1;
    }
}
