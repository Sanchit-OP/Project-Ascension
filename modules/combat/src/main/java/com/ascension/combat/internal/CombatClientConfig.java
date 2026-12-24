package com.ascension.combat.internal;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * This module's client-side settings, kept in {@code ascension_combat-client.toml}. Nothing here changes
 * what the game does, only what one player sees.
 */
public final class CombatClientConfig {

    public static final ModConfigSpec SPEC;
    public static final CombatClientConfig INSTANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        INSTANCE = new CombatClientConfig(builder);
        SPEC = builder.build();
    }

    /** How strongly the magic-hit screen tint shows, 0 (off) to 1. */
    public final ModConfigSpec.DoubleValue magicHitTint;

    /** How far your own strikes move your own camera, 0 (never) to 1. */
    public final ModConfigSpec.DoubleValue cameraMotion;

    /** How many of another player's effect particles you see, 0 to 1. */
    public final ModConfigSpec.DoubleValue otherPlayersEffects;

    /** Whether the view draws back for the player's own ultimates and finishers. */
    public final ModConfigSpec.BooleanValue ultimateCamera;

    /** How much blood there is, 0 (none) to 1. */
    public final ModConfigSpec.DoubleValue blood;

    private CombatClientConfig(ModConfigSpec.Builder builder) {
        builder.comment("What you see").push("display");

        magicHitTint = builder
                .comment(
                        "The faint blue tint at the edge of the screen when a magic hit lands on you",
                        "(blasts, fire, lightning, potions, the Warden's sonic boom...; see damage-kinds.md).",
                        "1 is the normal strength, which is already small. 0 turns it off.")
                .defineInRange("magicHitTint", 1.0, 0.0, 1.0);

        cameraMotion = builder
                .comment(
                        "How far your camera kicks and your view narrows for your own legendary items.",
                        "A kick is never more than 2 degrees, but for an ultimate, which may go to 5. A dash also widens your view for a quarter",
                        "of a second, a little more than sprinting does. 0 turns all of it off. Of other players only an ultimate that lands",
                        "within 16 blocks is felt, and less than your own.")
                .defineInRange("cameraMotion", 1.0, 0.0, 1.0);

        otherPlayersEffects = builder
                .comment(
                        "How many particles you see from other players' legendary items, from 0 (none) to 1 (all of them).",
                        "Marks on a target, such as Heartwood of Pallas's thorns, always show, because a teammate needs to see them.")
                .defineInRange("otherPlayersEffects", 0.6, 0.0, 1.0);

        ultimateCamera = builder
                .comment(
                        "Your view draws back while you aim an ultimate, use it or finish a mob, so that you see yourself do it, and then returns",
                        "to what you had. Off: it stays where it is.")
                .define("ultimateCamera", true);

        blood = builder
                .comment("How much blood an ultimate or a finisher draws, from 0 (none) to 1. It is little and dark even at 1. Skeletons and golems have none.")
                .defineInRange("blood", 1.0, 0.0, 1.0);

        builder.pop();
    }
}
