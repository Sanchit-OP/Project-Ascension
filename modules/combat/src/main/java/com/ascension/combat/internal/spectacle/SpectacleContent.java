package com.ascension.combat.internal.spectacle;

import com.ascension.combat.AscensionCombat;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * This module's own particles and sounds. The pictures come from {@code tools/generate-combat-effects.py} and the sounds from
 * {@code tools/generate-combat-sounds.py} and the two scripts it calls, for the bow and for the dashes; all of them are ours from nothing.
 */
public final class SpectacleContent {

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, AscensionCombat.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, AscensionCombat.MOD_ID);

    /** A sliver of light pulled into the bow while it is drawn. */
    public static final Supplier<SimpleParticleType> THORN_LIGHT = particle("thorn_light");
    /** What a thorn branch crumbles into: a coal that falls and dies. */
    public static final Supplier<SimpleParticleType> THORN_EMBER = particle("thorn_ember");
    /** A dark chip of bark, with no light in it. */
    public static final Supplier<SimpleParticleType> THORN_CHIP = particle("thorn_chip");

    /** Gold dust in the air. */
    public static final Supplier<SimpleParticleType> GILT_MOTE = particle("gilt_mote");

    public static final Supplier<SoundEvent> STASIS_BEGIN = sound("item.stasis.begin");
    /** One turn of the shimmer; it joins up with itself. */
    public static final Supplier<SoundEvent> STASIS_HOLD = sound("item.stasis.hold");
    public static final Supplier<SoundEvent> STASIS_END = sound("item.stasis.end");

    /** The whole pull, as long as the draw to a Hunt. */
    public static final Supplier<SoundEvent> HEARTWOOD_DRAW = sound("item.heartwood_of_pallas.draw");
    /** One turn of the bow kept drawn; it joins up with itself. */
    public static final Supplier<SoundEvent> HEARTWOOD_HOLD = sound("item.heartwood_of_pallas.hold");
    public static final Supplier<SoundEvent> HEARTWOOD_LOOSE = sound("item.heartwood_of_pallas.loose");
    public static final Supplier<SoundEvent> HEARTWOOD_FLIGHT = sound("item.heartwood_of_pallas.flight");
    public static final Supplier<SoundEvent> HEARTWOOD_HIT = sound("item.heartwood_of_pallas.hit");
    public static final Supplier<SoundEvent> HEARTWOOD_THORN = sound("item.heartwood_of_pallas.thorn");
    public static final Supplier<SoundEvent> HEARTWOOD_BURST = sound("item.heartwood_of_pallas.burst");
    public static final Supplier<SoundEvent> HEARTWOOD_MISS = sound("item.heartwood_of_pallas.miss");

    /** The storm let out of the bow. */
    public static final Supplier<SoundEvent> GALEFORCE_DASH = sound("item.galeforce.dash");
    /** A small turbine that spools up, carries its wearer and runs down. */
    public static final Supplier<SoundEvent> ROCKETBELT_DASH = sound("item.rocketbelt.dash");
    /** The pressure left over, let go half a second later: the moment it hurts whoever stands near. */
    public static final Supplier<SoundEvent> ROCKETBELT_VENT = sound("item.rocketbelt.vent");

    private SpectacleContent() {
    }

    public static void register(IEventBus modBus) {
        PARTICLES.register(modBus);
        SOUNDS.register(modBus);
    }

    private static Supplier<SimpleParticleType> particle(String name) {
        // False: these obey the player's own particle setting.
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, name)));
    }
}
