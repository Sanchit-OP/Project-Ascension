package com.ascension.combat.internal.enchanting;

import com.ascension.combat.AscensionCombat;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Attachments of the enchanting work, apart from the item and rune ones so the sessions don't share a file. */
public final class EnchantingAttachments {

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AscensionCombat.MOD_ID);

    /** Soulbound items waiting for their owner's respawn. Saved, and copied from the dead player to the new one. */
    public static final Supplier<AttachmentType<KeptItems>> KEPT_ITEMS = TYPES.register(
            "kept_items",
            () -> AttachmentType.builder(() -> new KeptItems())
                    .serialize(KeptItems.CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * What is in a player's Hidden Seams ({@link HiddenSeams}). Saved, and carried over a death: what falls has been taken out by then, and what is left in
     * it is Soulbound.
     */
    public static final Supplier<AttachmentType<ItemStackHandler>> SEAMS = TYPES.register("hidden_seams",
            () -> AttachmentType.serializable(() -> new ItemStackHandler(HiddenSeams.MOST_ROWS * HiddenSeams.ROW)).copyOnDeath().build());

    // The rest is never saved: it is about the next seconds, and goes with the mob, the arrow or the player it is kept on.

    static final Supplier<AttachmentType<FrostbiteEffects.Frost>> FROST = TYPES.register("frost",
            () -> AttachmentType.builder(() -> new FrostbiteEffects.Frost()).build());
    static final Supplier<AttachmentType<SpellburstEffects.Charge>> SPELLBURST = TYPES.register("spellburst",
            () -> AttachmentType.builder(() -> new SpellburstEffects.Charge()).build());
    static final Supplier<AttachmentType<ArrowEnchantEffects.Jumps>> JUMPS = TYPES.register("ricochet_jumps",
            () -> AttachmentType.builder(() -> new ArrowEnchantEffects.Jumps()).build());
    static final Supplier<AttachmentType<ShieldEnchantEffects.Rush>> RUSH = TYPES.register("shield_rush",
            () -> AttachmentType.builder(() -> new ShieldEnchantEffects.Rush()).build());
    /** The tick a swing with Blood Price was last paid for. */
    static final Supplier<AttachmentType<Long>> BLOOD_PAID_AT = TYPES.register("blood_paid_at", () -> AttachmentType.builder(() -> -1L).build());
    /** From when this player's Gravity Shot pulls again. */
    static final Supplier<AttachmentType<Long>> GRAVITY_READY_AT = TYPES.register("gravity_ready_at", () -> AttachmentType.builder(() -> 0L).build());
    /** Where a sneaking wearer of Hunter's Sight stood half a second ago. */
    static final Supplier<AttachmentType<Vec3>> WATCHES_FROM = TYPES.register("watches_from", () -> AttachmentType.builder(() -> Vec3.ZERO).build());
    /** Where a Grapple's hook has bitten into a block. */
    public static final Supplier<AttachmentType<Vec3>> BITTEN_AT = TYPES.register("grapple_bitten_at", () -> AttachmentType.builder(() -> Vec3.ZERO).build());

    /** Where a Grapple still owes this player the rest of a long pull, until their feet have left the ground. */
    static final Supplier<AttachmentType<GrappleEffects.Owed>> OWED_PULL = TYPES.register("grapple_owed_pull",
            () -> AttachmentType.builder(() -> new GrappleEffects.Owed(Vec3.ZERO, 0L)).build());

    private EnchantingAttachments() {
    }

    static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
