package com.ascension.soundtrack.client;

import com.ascension.soundtrack.AscensionSoundtrack;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.Reader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The rules for when our music plays, read from {@code assets/ascension_soundtrack/music_rules.json}
 * (ADR-0034). A client resource, so a resource pack can replace it; reloaded with the other resources.
 * A missing or broken file means no rules, and vanilla's music everywhere.
 */
public final class MusicRules {

    private static final Logger LOGGER = LoggerFactory.getLogger(MusicRules.class);

    public static final ResourceLocation FILE =
            ResourceLocation.fromNamespaceAndPath(AscensionSoundtrack.MOD_ID, "music_rules.json");

    /**
     * One track: a sound event from sounds.json, vanilla's own timing fields, and {@code share}, the part of
     * the picks that are ours (Sanchit, 2026-12-14: vanilla's music and ours take turns). 0.5 is every other
     * track on average; 1 is ours only (our own worlds, where vanilla has nothing of its own).
     */
    public record Track(ResourceLocation sound, int minDelay, int maxDelay, boolean replaceCurrent, double share,
                        Music music) {

        static Track of(ResourceLocation sound, int minDelay, int maxDelay, boolean replaceCurrent, double share) {
            // A direct holder: sounds are found by their id in sounds.json, so nothing is registered.
            Holder<SoundEvent> event = Holder.direct(SoundEvent.createVariableRangeEvent(sound));
            return new Track(sound, minDelay, maxDelay, replaceCurrent, Math.max(0.0, Math.min(1.0, share)),
                    new Music(event, minDelay, maxDelay, replaceCurrent));
        }

        /** The same track, cutting whatever is playing: used to end a boss track when the fight is over. */
        public Music replacing() {
            return replaceCurrent ? music : new Music(music.getEvent(), minDelay, maxDelay, true);
        }

        static final Codec<Track> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("sound").forGetter(Track::sound),
                Codec.INT.optionalFieldOf("min_delay", 12000).forGetter(Track::minDelay),
                Codec.INT.optionalFieldOf("max_delay", 24000).forGetter(Track::maxDelay),
                Codec.BOOL.optionalFieldOf("replace_current", false).forGetter(Track::replaceCurrent),
                Codec.DOUBLE.optionalFieldOf("share", 0.5).forGetter(Track::share)
        ).apply(i, Track::of));
    }

    /** Boss music while a Warden is near: starts inside one distance, stops outside a larger one. */
    public record WardenRule(Track music, double startDistance, double stopDistance) {
        static final Codec<WardenRule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Track.CODEC.fieldOf("music").forGetter(WardenRule::music),
                Codec.DOUBLE.optionalFieldOf("start_distance", 24.0).forGetter(WardenRule::startDistance),
                Codec.DOUBLE.optionalFieldOf("stop_distance", 48.0).forGetter(WardenRule::stopDistance)
        ).apply(i, WardenRule::new));
    }

    /** One dimension's music. The first situation that matches and has a track wins. */
    public record DimensionRule(Optional<Track> underwater, Optional<Track> underground, Optional<Track> night,
                                Optional<Track> day, Optional<Track> any, List<String> keepVanillaIn) {
        static final Codec<DimensionRule> CODEC = RecordCodecBuilder.create(i -> i.group(
                Track.CODEC.optionalFieldOf("underwater").forGetter(DimensionRule::underwater),
                Track.CODEC.optionalFieldOf("underground").forGetter(DimensionRule::underground),
                Track.CODEC.optionalFieldOf("night").forGetter(DimensionRule::night),
                Track.CODEC.optionalFieldOf("day").forGetter(DimensionRule::day),
                Track.CODEC.optionalFieldOf("any").forGetter(DimensionRule::any),
                Codec.STRING.listOf().optionalFieldOf("keep_vanilla_in", List.of()).forGetter(DimensionRule::keepVanillaIn)
        ).apply(i, DimensionRule::new));
    }

    public record Rules(Optional<Track> menu, Optional<Track> dragonFight, Optional<WardenRule> warden,
                        Map<ResourceLocation, DimensionRule> dimensions) {
        static final Codec<Rules> CODEC = RecordCodecBuilder.create(i -> i.group(
                Track.CODEC.optionalFieldOf("menu").forGetter(Rules::menu),
                Track.CODEC.optionalFieldOf("dragon_fight").forGetter(Rules::dragonFight),
                WardenRule.CODEC.optionalFieldOf("warden").forGetter(Rules::warden),
                Codec.unboundedMap(ResourceLocation.CODEC, DimensionRule.CODEC)
                        .optionalFieldOf("dimensions", Map.of()).forGetter(Rules::dimensions)
        ).apply(i, Rules::new));

        static final Rules NONE = new Rules(Optional.empty(), Optional.empty(), Optional.empty(), Map.of());
    }

    private static volatile Rules current = Rules.NONE;

    private MusicRules() {
    }

    public static Rules current() {
        return current;
    }

    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) MusicRules::reload);
    }

    private static void reload(ResourceManager resources) {
        Optional<Resource> resource = resources.getResource(FILE);
        if (resource.isEmpty()) {
            current = Rules.NONE;
            LOGGER.info("No {}: vanilla's music everywhere", FILE);
            return;
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            current = Rules.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> LOGGER.error("{} is broken, so vanilla's music plays: {}", FILE, error))
                    .orElse(Rules.NONE);
            LOGGER.info("Music rules: menu {}, dragon {}, warden {}, {} dimension(s)",
                    current.menu().isPresent(), current.dragonFight().isPresent(), current.warden().isPresent(),
                    current.dimensions().size());
        } catch (Exception e) {
            current = Rules.NONE;
            LOGGER.error("Could not read {}, so vanilla's music plays", FILE, e);
        }
    }
}
