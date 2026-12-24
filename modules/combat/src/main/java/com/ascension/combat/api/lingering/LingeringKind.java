package com.ascension.combat.api.lingering;

import java.util.Map;
import java.util.Optional;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.CombatStats;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageType;

/**
 * One kind of damage over time, as data: {@code data/<namespace>/ascension_combat/lingering/<name>.json} (docs/technical/lingering-damage.md).
 *
 * @param damageType what it is dealt as; the type's tags decide whether Armor or Magic Resist meets it
 * @param color      the kind's one colour, 0xRRGGBB: its motes, its tint and its numbers
 * @param duration   how long one hit makes it last, in ticks
 * @param interval   how far apart its beats are, in ticks
 * @param amount     what it deals over its whole length, before the target's defence
 * @param perStat    what each point of the attacker's stats adds to that
 * @param atMost     what the two together never go over
 * @param again      what a second hit does while it runs
 * @param stacks     how many hits count together, for {@link Again#STACK}
 */
public record LingeringKind(Holder<DamageType> damageType, int color, int duration, int interval, Share amount, Map<CombatStat, Share> perStat,
        Optional<Share> atMost, Again again, int stacks) {

    public static final ResourceKey<Registry<LingeringKind>> REGISTRY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "lingering"));

    /** An amount of damage: points, and a share of the target's whole health. */
    public record Share(double flat, double maxHealth) {

        public static final Codec<Share> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("flat", 0.0).forGetter(Share::flat),
                Codec.DOUBLE.optionalFieldOf("max_health", 0.0).forGetter(Share::maxHealth)).apply(instance, Share::new));

        public static final Share NONE = new Share(0.0, 0.0);

        public double of(double health) {
            return flat + maxHealth * health;
        }
    }

    /** What a second hit does while the first one's damage still runs. In every case the beats go on as they were: it lasts longer, it never starts anew. */
    public enum Again implements StringRepresentable {
        /** One on the target, whoever set it. A stronger one takes its place; a weaker one from somebody else changes nothing. */
        ONE("one"),
        /** One for each attacker, side by side. */
        EACH("each"),
        /** One on the target that grows with every hit, up to {@link LingeringKind#stacks}. */
        STACK("stack"),
        /** A debt: every hit adds its own amount to what is still to come, and the whole of it is paid by the end. */
        ADD("add");

        public static final Codec<Again> CODEC = StringRepresentable.fromEnum(Again::values);

        private final String name;

        Again(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(LingeringKind::readColor, color -> String.format("#%06X", color));

    public static final Codec<LingeringKind> CODEC = RecordCodecBuilder.<LingeringKind>create(instance -> instance.group(
            // Lazily: loading DamageType loads every sound of the game, and unit tests have no game.
            Codec.lazyInitialized(() -> DamageType.CODEC).fieldOf("damage_type").forGetter(LingeringKind::damageType),
            COLOR.fieldOf("color").forGetter(LingeringKind::color),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(LingeringKind::duration),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 10).forGetter(LingeringKind::interval),
            Share.CODEC.optionalFieldOf("amount", Share.NONE).forGetter(LingeringKind::amount),
            Codec.unboundedMap(CombatStats.CODEC, Share.CODEC).optionalFieldOf("per_stat", Map.of()).forGetter(LingeringKind::perStat),
            Share.CODEC.optionalFieldOf("at_most").forGetter(LingeringKind::atMost),
            Again.CODEC.optionalFieldOf("again", Again.ONE).forGetter(LingeringKind::again),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("stacks", 1).forGetter(LingeringKind::stacks)).apply(instance, LingeringKind::new))
            .validate(kind -> kind.duration % kind.interval == 0 ? DataResult.success(kind)
                    : DataResult.error(() -> "duration " + kind.duration + " is no whole number of intervals of " + kind.interval));

    private static DataResult<Integer> readColor(String text) {
        try {
            return text.matches("#[0-9A-Fa-f]{6}") ? DataResult.success(Integer.parseInt(text.substring(1), 16))
                    : DataResult.error(() -> "not a colour like #A0FFC8: " + text);
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "not a colour: " + text);
        }
    }

    /** How many beats one hit is worth. */
    public int beats() {
        return duration / interval;
    }
}
