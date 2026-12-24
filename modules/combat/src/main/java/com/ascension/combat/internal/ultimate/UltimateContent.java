package com.ascension.combat.internal.ultimate;

import com.ascension.combat.AscensionCombat;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** What ultimates keep on players and on bosses. */
public final class UltimateContent {

    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AscensionCombat.MOD_ID);

    static final Supplier<AttachmentType<UltimateState>> STATE = TYPES.register("ultimate",
            () -> AttachmentType.builder(() -> new UltimateState()).serialize(UltimateState.CODEC).copyOnDeath().build());

    /** Fight-local, so it is not saved. */
    static final Supplier<AttachmentType<UltimateState.Crowd>> CROWD = TYPES.register("ultimate_crowd", () -> AttachmentType.builder(() -> new UltimateState.Crowd()).build());

    private UltimateContent() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
