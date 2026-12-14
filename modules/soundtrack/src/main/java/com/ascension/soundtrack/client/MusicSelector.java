package com.ascension.soundtrack.client;

import com.ascension.soundtrack.client.MusicRules.DimensionRule;
import com.ascension.soundtrack.client.MusicRules.Rules;
import com.ascension.soundtrack.client.MusicRules.Track;
import com.ascension.soundtrack.internal.SoundtrackConfig;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Chooses our music in place of vanilla's (ADR-0034), through NeoForge's {@link SelectMusicEvent}: vanilla's
 * sounds.json is never touched, so other mods and resource packs keep their music and, with this jar absent,
 * nothing changes.
 *
 * <p>In order: the title screen; the dragon fight; a Warden nearby; then the player's dimension (underwater,
 * underground, night or day, any). Anything without a rule, and any rule whose sound is missing (a resource
 * pack took it out), keeps vanilla's choice. A screen with its own music (the credits) is left alone.
 *
 * <p>Runs at high priority, as NeoForge's javadoc advises for dimension music, so a mod with music for one
 * structure or situation can still override ours after us.
 *
 * <p>Ours and vanilla's take turns (Sanchit, 2026-12-14). Each time a track ends, one roll decides whether
 * the next is ours; a rule is used only when the roll falls inside its {@code share}. The roll holds until
 * that track is over, so the choice never changes under a playing track (the game would cut it). When it is
 * vanilla's turn, vanilla's own choice stands, biome music and all.
 *
 * <p>Boss tracks ({@code replace_current}, no delay) start at once. When the fight is over the next choice is
 * made to cut the boss track, which would otherwise play on to its end.
 */
public final class MusicSelector {

    private static final ResourceLocation MENU = SoundEvents.MUSIC_MENU.value().getLocation();
    private static final ResourceLocation DRAGON = SoundEvents.MUSIC_DRAGON.value().getLocation();

    /** What the last selection was, for the dev checks and the debug log: "vanilla" or a rule's name. */
    private static String lastDecision = "vanilla";

    private static final java.util.Random RANDOM = new java.util.Random();
    /** This turn's roll, 0 to 1: ours where it is under the rule's share. Re-rolled when a track ends. */
    private static double roll = RANDOM.nextDouble();
    private static boolean wasPlaying;
    /** Set by the dev checks to fix the roll; null in play. */
    @Nullable
    private static Double fixedRoll;

    private MusicSelector() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.HIGH, MusicSelector::onSelect);
    }

    public static String lastDecision() {
        return lastDecision;
    }

    /** For the dev checks only: fixes the roll (0 = always ours, 1 = always vanilla's), or null to roll again. */
    public static void fixRollForChecks(@Nullable Double value) {
        fixedRoll = value;
    }

    private static void onSelect(SelectMusicEvent event) {
        if (!SoundtrackConfig.INSTANCE.enabled.get() || event.getMusic() == null) {
            lastDecision = "vanilla";
            return;
        }
        event.setMusic(select(event.getMusic(), event.getPlayingMusic()));
    }

    /** The music to play, given what vanilla (or an earlier listener) chose and what is playing now. */
    public static Music select(Music original, @Nullable SoundInstance playing) {
        Rules rules = MusicRules.current();
        if (playing == null && wasPlaying) {
            roll = RANDOM.nextDouble(); // a track has ended: a new turn
        }
        wasPlaying = playing != null;
        double turn = fixedRoll != null ? fixedRoll : roll;
        Choice choice = choose(rules, original);
        Music music = original;
        if (choice != null && turn < choice.track.share()
                && Minecraft.getInstance().getSoundManager().getSoundEvent(choice.track.sound()) != null) {
            music = choice.track.music();
            lastDecision = choice.name;
        } else {
            lastDecision = "vanilla";
        }
        if (playing != null && isBossTrack(rules, playing.getLocation())
                && !playing.getLocation().equals(music.getEvent().value().getLocation()) && !music.replaceCurrentMusic()) {
            // The fight is over: cut the boss track rather than let it play on for minutes.
            music = new Music(music.getEvent(), music.getMinDelay(), music.getMaxDelay(), true);
        }
        return music;
    }

    private record Choice(String name, Track track) {
    }

    @Nullable
    private static Choice choose(Rules rules, Music original) {
        Minecraft minecraft = Minecraft.getInstance();
        ResourceLocation vanilla = original.getEvent().value().getLocation();
        LocalPlayer player = minecraft.player;

        if (player == null || minecraft.level == null) {
            return vanilla.equals(MENU) ? named("menu", rules.menu()) : null;
        }
        if (vanilla.equals(DRAGON)) {
            return named("dragon_fight", rules.dragonFight());
        }
        if (minecraft.screen != null && minecraft.screen.getBackgroundMusic() != null) {
            return null; // the credits, or another screen with music of its own
        }
        if (rules.warden().isPresent()) {
            MusicRules.WardenRule warden = rules.warden().get();
            if (WardenWatch.fighting(warden.startDistance(), warden.stopDistance())) {
                return new Choice("warden", warden.music());
            }
        }

        Level level = minecraft.level;
        ResourceLocation dimension = level.dimension().location();
        DimensionRule rule = rules.dimensions().get(dimension);
        if (rule == null) {
            return null;
        }
        BlockPos feet = player.blockPosition();
        if (!rule.keepVanillaIn().isEmpty() && keepsVanilla(level.getBiome(feet), rule)) {
            return null;
        }
        String where = dimension + " ";
        if (rule.underwater().isPresent() && player.isUnderWater()) {
            return new Choice(where + "underwater", rule.underwater().get());
        }
        if (rule.underground().isPresent()) {
            BlockPos eyes = BlockPos.containing(player.getEyePosition());
            if (eyes.getY() < level.getSeaLevel() && !level.canSeeSky(eyes)) {
                return new Choice(where + "underground", rule.underground().get());
            }
        }
        long time = level.getDayTime() % 24000L;
        boolean night = time >= 13000L && time < 23000L;
        if (night && rule.night().isPresent()) {
            return new Choice(where + "night", rule.night().get());
        }
        if (!night && rule.day().isPresent()) {
            return new Choice(where + "day", rule.day().get());
        }
        return rule.any().map(track -> new Choice(where + "any", track)).orElse(null);
    }

    @Nullable
    private static Choice named(String name, Optional<Track> track) {
        return track.map(t -> new Choice(name, t)).orElse(null);
    }

    private static boolean keepsVanilla(Holder<Biome> biome, DimensionRule rule) {
        for (String entry : rule.keepVanillaIn()) {
            if (entry.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(entry.substring(1));
                if (tag != null && biome.is(TagKey.create(Registries.BIOME, tag))) {
                    return true;
                }
            } else {
                ResourceLocation id = ResourceLocation.tryParse(entry);
                if (id != null && biome.is(id)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isBossTrack(Rules rules, ResourceLocation sound) {
        return rules.dragonFight().map(t -> t.sound().equals(sound)).orElse(false)
                || rules.warden().map(w -> w.music().sound().equals(sound)).orElse(false);
    }
}
