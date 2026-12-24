package com.ascension.combat.internal.finisher;

import com.ascension.combat.AscensionCombat;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** What finishers keep on players and on the mobs they hold. None of it is saved: a hold ends with the world it is in. */
public final class FinisherContent {

    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AscensionCombat.MOD_ID);

    static final Supplier<AttachmentType<FinisherState>> STATE = TYPES.register("finisher", () -> AttachmentType.builder(FinisherState::new).build());

    static final Supplier<AttachmentType<FinisherState.Held>> HELD = TYPES.register("finisher_held", () -> AttachmentType.builder(FinisherState.Held::new).build());

    private FinisherContent() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
