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

    /** What each legendary sounds like as it does its one thing (docs/progression/legendary-sounds.md). */
    public static final Supplier<SoundEvent> WRAITHBLADE_BLINK = sound("item.wraithblade.blink");
    public static final Supplier<SoundEvent> DARKEN_BLADE_BURST = sound("item.darken_blade.burst");
    public static final Supplier<SoundEvent> SUNDERER_PRIME = sound("item.divine_sunderer.prime");
    public static final Supplier<SoundEvent> SUNDERER_HIT = sound("item.divine_sunderer.hit");
    public static final Supplier<SoundEvent> STONEPLATE_SHIELD = sound("item.gargoyle_stoneplate.shield");
    public static final Supplier<SoundEvent> DESPAIR_PULSE = sound("item.unending_despair.pulse");
    public static final Supplier<SoundEvent> STERAKS_TRIGGER = sound("item.steraks_harness.trigger");
    public static final Supplier<SoundEvent> NIGHT_ARMED = sound("item.edge_of_night.armed");
    public static final Supplier<SoundEvent> NIGHT_SAVED = sound("item.edge_of_night.saved");
    public static final Supplier<SoundEvent> SHOJIN_ONE = sound("item.spear_of_shojin.one");
    public static final Supplier<SoundEvent> SHOJIN_TWO = sound("item.spear_of_shojin.two");
    public static final Supplier<SoundEvent> SHOJIN_THREE = sound("item.spear_of_shojin.three");
    public static final Supplier<SoundEvent> MASK_FULL = sound("item.protean_mask.full");
    public static final Supplier<SoundEvent> MASK_BACKFIRE = sound("item.protean_mask.backfire");
    public static final Supplier<SoundEvent> AXE_DENT = sound("item.darius_axe.dent");
    public static final Supplier<SoundEvent> AXE_LAST = sound("item.darius_axe.last");
    public static final Supplier<SoundEvent> HUNGER_DRINK = sound("item.endless_hunger.drink");

    /** The four ultimates, and the small sign that one is ready. */
    public static final Supplier<SoundEvent> ULTIMATE_READY = sound("ultimate.ready");
    public static final Supplier<SoundEvent> LAST_WORD_RISE = sound("ultimate.last_word.rise");
    public static final Supplier<SoundEvent> LAST_WORD_LAND = sound("ultimate.last_word.land");
    public static final Supplier<SoundEvent> NOBODY_SAW_STANCE = sound("ultimate.nobody_saw.stance");
    public static final Supplier<SoundEvent> NOBODY_SAW_GONE = sound("ultimate.nobody_saw.gone");
    public static final Supplier<SoundEvent> NOBODY_SAW_CUT = sound("ultimate.nobody_saw.cut");
    public static final Supplier<SoundEvent> NOBODY_SAW_BACK = sound("ultimate.nobody_saw.back");
    public static final Supplier<SoundEvent> NOBODY_SAW_OPEN = sound("ultimate.nobody_saw.open");
    public static final Supplier<SoundEvent> FALLING_SKY_RISE = sound("ultimate.falling_sky.rise");
    public static final Supplier<SoundEvent> FALLING_SKY_CRACK = sound("ultimate.falling_sky.crack");
    public static final Supplier<SoundEvent> FALLING_SKY_PULL = sound("ultimate.falling_sky.pull");
    public static final Supplier<SoundEvent> FALLING_SKY_STAR = sound("ultimate.falling_sky.star");
    public static final Supplier<SoundEvent> FALLING_SKY_LAST = sound("ultimate.falling_sky.last");
    public static final Supplier<SoundEvent> HOLD_HERE_STAND = sound("ultimate.hold_here.stand");
    public static final Supplier<SoundEvent> HOLD_HERE_KNOCK = sound("ultimate.hold_here.knock");
    public static final Supplier<SoundEvent> HOLD_HERE_FALL = sound("ultimate.hold_here.fall");

    /** Finishers, by hand and from afar. */
    public static final Supplier<SoundEvent> FINISH_GRAB = sound("ultimate.finisher.grab");
    public static final Supplier<SoundEvent> FINISH_THRUST = sound("ultimate.finisher.thrust");
    public static final Supplier<SoundEvent> FINISH_SPLIT = sound("ultimate.finisher.split");
    public static final Supplier<SoundEvent> FINISH_TRIP = sound("ultimate.finisher.trip");
    public static final Supplier<SoundEvent> FINISH_CHOP = sound("ultimate.finisher.chop");
    public static final Supplier<SoundEvent> FINISH_NAIL = sound("ultimate.finisher.nail");
    public static final Supplier<SoundEvent> FINISH_LOOSE = sound("ultimate.finisher.loose");
    public static final Supplier<SoundEvent> FINISH_PIERCE = sound("ultimate.finisher.pierce");
    public static final Supplier<SoundEvent> FINISH_THROW = sound("ultimate.finisher.throw");
    public static final Supplier<SoundEvent> FINISH_PULL = sound("ultimate.finisher.pull");
    public static final Supplier<SoundEvent> FINISH_LOW_CUT = sound("ultimate.finisher.low_cut");
    public static final Supplier<SoundEvent> FINISH_HALVES = sound("ultimate.finisher.halves");
    public static final Supplier<SoundEvent> UNMAKE_LIFT = sound("ultimate.finisher.lift");
    public static final Supplier<SoundEvent> UNMAKE_APART = sound("ultimate.finisher.apart");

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
