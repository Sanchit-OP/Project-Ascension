package com.ascension.worlds.api;

import com.ascension.core.api.WorldEnvironment;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

/**
 * A world you can travel to, and where it is.
 *
 * <p><strong>A planet references a dimension. It does not define one.</strong> Minecraft already
 * has a data-driven dimension system &mdash; {@code dimension}, {@code dimension_type}, biomes,
 * noise settings &mdash; which datapacks author well and every worldgen tool already understands.
 * Competing with that would put this module in the worldgen business and break those tools. So
 * {@link #surface()} points at a dimension somebody else's JSON created.
 *
 * <p><strong>And this describes where a world is and what it is like, not what happens on it.</strong>
 * {@code docs/progression/planets.md} lists required fields per planet &mdash; boss, dungeon,
 * resource gate, movement mechanic &mdash; and that is an authoring checklist, not a schema. A
 * boss is an entity in a structure. Putting those here would make one record that everything
 * depends on and nothing can change.
 *
 * <p>Design record: {@code docs/technical/worlds-api.md}.
 *
 * @param surface     the dimension a player lands in
 * @param space       where the planet sits in interplanetary space
 * @param environment what the air is like there; defaults to {@link WorldEnvironment#EARTHLIKE}
 * @param order       sort order for listings; ties broken by id
 * @param color       packed {@code 0xRRGGBB} colour of the disc drawn for this planet in space
 *                    when it has no art of its own there (an {@code ascension_space} client
 *                    resource); defaults to {@code 0xFFFFFF}. Cosmetic only, read by
 *                    {@code SpaceSkyRenderer}: it tells placeholder discs apart at a glance.
 * @param weather     a hazardous weather event this surface can have, if any. Absent by default
 *                    &mdash; most planets (Earth included) have none of this kind, and nothing
 *                    about vanilla rain/snow is affected either way; see {@link Weather}.
 * @param hazard      something in this surface's air that harms anyone not warded against it, if
 *                    anything: the Nether's rot. Absent by default; see {@link Hazard}.
 * @param arrivalPoint the column {@code [x, z]} that arrivals with no remembered spot land over,
 *                    instead of the world's centre. Absent by default. The End sets it so a ship
 *                    coming down does not arrive over the Dragon's arena.
 * @param fallsToSpace whether falling out of the bottom of this world carries you back into
 *                    space instead of into the void's damage. Absent means false. The End sets
 *                    it: its islands hang in nothing, and the way down leads out of the belt.
 */
public record Planet(
        ResourceKey<Level> surface,
        SpacePosition space,
        WorldEnvironment environment,
        int order,
        int color,
        Optional<Weather> weather,
        Optional<Hazard> hazard,
        Optional<List<Integer>> arrivalPoint,
        boolean fallsToSpace) {

    public static final Codec<Planet> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(
                    ResourceKey.codec(Registries.DIMENSION).fieldOf("surface")
                            .forGetter(Planet::surface),
                    SpacePosition.CODEC.fieldOf("space").forGetter(Planet::space),
                    WorldEnvironment.CODEC.optionalFieldOf("environment", WorldEnvironment.EARTHLIKE)
                            .forGetter(Planet::environment),
                    Codec.INT.optionalFieldOf("order", 0).forGetter(Planet::order),
                    Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(Planet::color),
                    Weather.CODEC.optionalFieldOf("weather").forGetter(Planet::weather),
                    Hazard.CODEC.optionalFieldOf("hazard").forGetter(Planet::hazard),
                    Codec.INT.listOf().validate(l -> l.size() == 2
                                    ? DataResult.success(l)
                                    : DataResult.error(() -> "arrival_point must be exactly [x, z]"))
                            .optionalFieldOf("arrival_point").forGetter(Planet::arrivalPoint),
                    Codec.BOOL.optionalFieldOf("falls_to_space", false).forGetter(Planet::fallsToSpace))
            .apply(instance, Planet::new));

    /** The x of the column unremembered arrivals land over: {@link #arrivalPoint} or 0. */
    public int arrivalX() {
        return arrivalPoint.map(p -> p.get(0)).orElse(0);
    }

    /** The z of the column unremembered arrivals land over: {@link #arrivalPoint} or 0. */
    public int arrivalZ() {
        return arrivalPoint.map(p -> p.get(1)).orElse(0);
    }

    /**
     * Something in a world's air that lays an effect on every player not warded against it.
     * Built for the Nether's rot (ADR-0017, {@code docs/lore/the-nether.md}): without gold on you,
     * the burning world slowly withers you.
     *
     * <p><strong>Not an atmosphere.</strong> {@link WorldEnvironment} says whether a player can
     * breathe, and {@code ascension-atmosphere} answers it with lungs and tanks. A hazard is
     * breathable air that hurts, and the answer to it is something worn, so it lives here with
     * the world that has it.
     *
     * <p>Renewed while a player stays unwarded, and left to run out once they are warded, so
     * the rot lingers a few seconds after putting gold on rather than being cured by it (which
     * would also cure a wither skeleton's hit).
     *
     * @param effect    the effect laid on an unwarded player
     * @param amplifier its level, from 0
     * @param duration  how long one dose lasts, in ticks; also how long it lingers once warded
     * @param ward      what keeps it off
     * @param message   shown on the action bar when the effect starts, if anything
     */
    public record Hazard(
            Holder<MobEffect> effect, int amplifier, int duration, Ward ward, Optional<Component> message) {

        /**
         * A dose must outlast the check that renews it (once a second), or the effect would
         * blink off between checks and its damage clock with it.
         */
        public static final int MIN_DURATION = 40;

        public static final Codec<Hazard> CODEC = RecordCodecBuilder.create(instance -> instance
                .group(
                        BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect")
                                .forGetter(Hazard::effect),
                        Codec.intRange(0, 255).optionalFieldOf("amplifier", 0)
                                .forGetter(Hazard::amplifier),
                        Codec.intRange(MIN_DURATION, Integer.MAX_VALUE)
                                .optionalFieldOf("duration_ticks", 100)
                                .forGetter(Hazard::duration),
                        Ward.CODEC.fieldOf("ward").forGetter(Hazard::ward),
                        ComponentSerialization.CODEC.optionalFieldOf("message")
                                .forGetter(Hazard::message))
                .apply(instance, Hazard::new));
    }

    /**
     * What keeps a {@link Hazard} off: something worn in an armour slot. Any one piece is enough.
     *
     * @param items        armour in this item tag wards it off
     * @param calmsPiglins armour that keeps piglins calm wards it off too (NeoForge's
     *                     {@code makesPiglinsNeutral}), so another mod's gold armour counts
     *                     without being tagged. For the rot, gold and the piglins' rule are one thing.
     * @param enchantments armour with an enchantment in this tag wards it off, whatever it is made of
     */
    public record Ward(Optional<TagKey<Item>> items, boolean calmsPiglins, Optional<TagKey<Enchantment>> enchantments) {

        public Ward(Optional<TagKey<Item>> items, boolean calmsPiglins) {
            this(items, calmsPiglins, Optional.empty());
        }

        public static final Codec<Ward> CODEC = RecordCodecBuilder.create(instance -> instance
                .group(
                        TagKey.hashedCodec(Registries.ITEM).optionalFieldOf("items")
                                .forGetter(Ward::items),
                        Codec.BOOL.optionalFieldOf("calms_piglins", false)
                                .forGetter(Ward::calmsPiglins),
                        TagKey.hashedCodec(Registries.ENCHANTMENT).optionalFieldOf("enchantments")
                                .forGetter(Ward::enchantments))
                .apply(instance, Ward::new));
    }

    /**
     * A recurring hazard that isn't vanilla rain or snow &mdash; both of which are structurally
     * unavailable to a custom dimension anyway, since Minecraft's weather clock is shared with the
     * Overworld regardless of what a datapack declares (see {@code SpaceSpecialEffects} and
     * {@code MoonSpecialEffects}, which exist specifically to guarantee vanilla weather can never
     * render on a world that has none). This is a second, independent mechanism this module owns
     * outright: a per-surface timer that flips a boolean on and off, synced to whoever is standing
     * on that surface, with {@link #type} selecting how it looks and what it costs.
     *
     * <p><strong>One field decides behaviour, not several types in Java.</strong> Per
     * {@code worlds-api.md}'s "frugal in JSON, generous in Java" rule, adding a second kind of
     * weather later (a planet 4-7 idea, a radiation storm, whatever) means a new {@code type} id
     * and a new client-side renderer registered against it &mdash; not a new schema shape. The
     * timing fields below are shared by every type; only the client-side visual/visibility
     * treatment varies per {@link #type}.
     *
     * @param type               which renderer handles this &mdash; {@code ascension_worlds:dust_storm}
     *                           is the only one that exists right now.
     * @param averageIntervalTicks roughly how often a storm starts, in ticks, averaged over time
     *                           (actual gaps are randomised around this, the same way vanilla
     *                           varies rain timing rather than using a fixed clock)
     * @param durationTicks      how long a storm lasts once it starts
     * @param visibilityBlocks   render distance while a storm is active, in blocks &mdash; the
     *                           mechanical teeth of the effect
     */
    public record Weather(
            ResourceLocation type, int averageIntervalTicks, int durationTicks, int visibilityBlocks) {

        public static final Codec<Weather> CODEC = RecordCodecBuilder.create(instance -> instance
                .group(
                        ResourceLocation.CODEC.fieldOf("type").forGetter(Weather::type),
                        Codec.intRange(20, Integer.MAX_VALUE)
                                .optionalFieldOf("average_interval_ticks", 24000)
                                .forGetter(Weather::averageIntervalTicks),
                        Codec.intRange(20, Integer.MAX_VALUE)
                                .optionalFieldOf("duration_ticks", 3000)
                                .forGetter(Weather::durationTicks),
                        Codec.intRange(1, Integer.MAX_VALUE)
                                .optionalFieldOf("visibility_blocks", 12)
                                .forGetter(Weather::visibilityBlocks))
                .apply(instance, Weather::new));
    }

    /**
     * Where a planet sits in the shared interplanetary space dimension, and how big it is there.
     *
     * <p><strong>Two-dimensional, and that is a hard limit rather than a simplification.</strong>
     * A dimension's height caps in the low thousands while X and Z run to nearly thirty million,
     * so Y cannot carry interplanetary distance. Planets therefore lie on a plane. Which turns
     * out to be a gift: a plane can be drawn on a chart, and
     * {@code ADR-0010} made navigation a real design problem that a chart is the answer to.
     *
     * <p>Note this constrains only the <em>layout</em>. Space itself is an ordinary dimension and
     * a ship moves through it in three dimensions like anything else.
     *
     * @param x              position along X in the space dimension
     * @param z              position along Z in the space dimension
     * @param bodyRadius     apparent size of the body, and the volume you cannot fly into
     * @param approachRadius distance within which descent to {@link #surface()} is possible
     */
    public record SpacePosition(int x, int z, int bodyRadius, int approachRadius) {

        private static final Codec<List<Integer>> POSITION_CODEC = Codec.INT.listOf().validate(
                list -> list.size() == 2
                        ? DataResult.success(list)
                        : DataResult.error(() ->
                                "position must be exactly [x, z], got " + list.size() + " values"));

        public static final Codec<SpacePosition> CODEC = RecordCodecBuilder
                .<SpacePosition>create(instance -> instance
                        .group(
                                POSITION_CODEC.fieldOf("position")
                                        .forGetter(p -> List.of(p.x(), p.z())),
                                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("body_radius")
                                        .forGetter(SpacePosition::bodyRadius),
                                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("approach_radius")
                                        .forGetter(SpacePosition::approachRadius))
                        .apply(instance, (position, body, approach) ->
                                new SpacePosition(position.get(0), position.get(1), body, approach)))
                .validate(SpacePosition::validate);

        /**
         * The approach shell must be wider than the body.
         *
         * <p>Not a tidiness check. The shell is what a player aims at, and it has to be reachable
         * before the body they cannot fly into. A shell inside the body would mean aiming at a
         * planet, arriving, and bouncing off it &mdash; which reads as a broken mod rather than a
         * misconfigured datapack, so it fails at load with a message instead.
         */
        private static DataResult<SpacePosition> validate(SpacePosition position) {
            if (position.approachRadius() <= position.bodyRadius()) {
                return DataResult.error(() -> "approach_radius (" + position.approachRadius()
                        + ") must be greater than body_radius (" + position.bodyRadius()
                        + "); otherwise the planet cannot be approached");
            }
            return DataResult.success(position);
        }

        /** Squared distance from this planet to a point in space. Squared, to avoid the sqrt. */
        public long distanceSquaredTo(int otherX, int otherZ) {
            long dx = (long) otherX - x;
            long dz = (long) otherZ - z;
            return dx * dx + dz * dz;
        }
    }
}
