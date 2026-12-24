package com.ascension.combat.client.dev;

import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.internal.net.AbilityKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * Heartwood's sounds held against what its player does: the use key is pressed and let go as a hand would, and every sound the game then starts is written
 * down with when it began, how loud it was in each tick and when it was over. A part of {@link RadianceShots}: the word {@code sounds} in
 * {@code worn-shots.txt}. The {@code TRACK} lines are what {@code tools/} needs to put the same moment together again for a person to hear.
 */
final class BowSounds {

    /** One sound: its name, the tick it began in, and how loud it reached the player's ear in every tick since. */
    private static final class Heard {
        private final String name;
        private final SoundInstance sound;
        private final int began;
        private final List<Float> loud = new ArrayList<>();
        private int over = -1;

        private Heard(String name, SoundInstance sound, int began) {
            this.name = name;
            this.sound = sound;
            this.began = began;
        }
    }

    private static final List<Heard> HEARD = new ArrayList<>();
    private static DevScript script;
    private static int clock;
    private static int released;
    private static int checks;
    private static int failures;

    private BowSounds() {
    }

    static void steps(DevScript into, IEventBus bus) {
        script = into;
        bus.addListener(EventPriority.LOWEST, (PlaySoundEvent event) -> {
            SoundInstance sound = event.getSound();
            if (sound != null) {
                String path = sound.getLocation().getPath();
                if (path.contains("heartwood") || path.contains("arrow")) {
                    HEARD.add(new Heard(path.substring(path.lastIndexOf("heartwood_of_pallas.") < 0 ? 0 : path.lastIndexOf('.') + 1), sound, clock));
                }
            }
        });
        bus.addListener((ClientTickEvent.Post event) -> listen());

        into.add(20, () -> {
            for (String line : new String[] {"gamemode survival", "time set 2500", "clear @s", "tp @s 0.5 181 0.5 0 0",
                "item replace entity @s hotbar.0 with ascension_combat:heartwood_of_pallas", "item replace entity @s hotbar.8 with minecraft:arrow 64",
                "summon minecraft:iron_golem 0.5 181 9.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}"}) {
                GalleryShots.command(line);
            }
            Minecraft.getInstance().player.getInventory().selected = 0;
            SpectacleShots.ownEyes();
        });
        rest();
        draw("let go early, at 12 ticks", 12, 40, () -> {
            check("the draw begins with the pull", one("draw") && first("draw").began <= 2);
            check("and is over a tick or two after it is let go: " + (first("draw").over - released), stopsAtRelease("draw"));
            check("no held bow and no Hunt", none("hold") && none("flight"));
            check("the ordinary arrow leaves with this bow's string, softer, and not with the game's", one("loose") && first("loose").sound.getVolume() < 0.9f && none("entity.arrow.shoot"));
        });
        draw("let go at once: no arrow", 1, 20, () -> {
            check("the draw stops", one("draw") && stopsAtRelease("draw"));
            check("and nothing is loosed", none("loose") && none("entity.arrow.shoot"));
        });
        into.add(15, () -> begin("another item taken in hand at 15 ticks", true));
        into.add(0, () -> {
            released = clock;
            player().getInventory().selected = 3;
        });
        into.add(20, () -> use(false));
        into.add(10, () -> {
            judge();
            check("the draw stops", one("draw") && stopsAtRelease("draw"));
            check("and nothing is loosed", none("loose") && none("entity.arrow.shoot"));
            player().getInventory().selected = 0;
        });
        draw("an arrow for a thorn, at 20 ticks", 20, 10, () -> check("a thorn grows", !none("thorn")));
        draw("a Hunt held for a second, through a golem into the ground", 57, 60, () -> {
            check("the draw lasts as long as the pull, 35 ticks: " + (first("draw").over - first("draw").began), one("draw") && Math.abs(first("draw").over - 37) <= 4);
            check("the held bow takes over from it, tick " + first("hold").began + ", and lasts until the release", one("hold") && Math.abs(first("hold").began - 33) <= 2 && stopsAtRelease("hold"));
            check("one loose, at full strength, and none of the game's", one("loose") && first("loose").sound.getVolume() > 0.99f && none("entity.arrow.shoot")
                    && first("loose").began - released <= 3);
            check("the flight begins with it and ends with it, " + (first("flight").over - first("flight").began) + " ticks", one("flight") && first("flight").began == first("loose").began);
            check("it strikes: hit and burst together", first("hit").began - first("burst").began <= 1 && one("burst") && first("hit").began > first("loose").began);
            check("the game's own arrow hit is not heard", none("entity.arrow.hit"));
        });
        draw("drawn in full while the Hunt rests", 45, 30, () -> {
            check("draw, held bow and loose are there, all softer", one("draw") && one("hold") && one("loose") && first("draw").sound.getVolume() < 0.9f
                    && first("loose").sound.getVolume() < 0.9f);
            check("no Hunt flies", none("flight") && none("burst"));
        });
        into.add(5, () -> GalleryShots.command("kill @e[type=minecraft:iron_golem,distance=..30]"));
        rest();
        draw("a Hunt loosed as soon as it is ready, at nobody", 36, 40, () -> {
            check("draw and held bow stop with the release", stopsAtRelease("draw") && stopsAtRelease("hold"));
            check("loose and flight, then the ground: hit and the dead thorns", one("loose") && one("flight") && !none("hit") && one("miss") && none("burst"));
        });
        into.add(10, () -> begin("let go at 10 ticks and drawn again at once", true));
        into.add(0, () -> use(false));
        into.add(12, () -> use(true));
        into.add(0, () -> {
            released = clock;
            use(false);
        });
        into.add(30, () -> { });
        into.add(5, () -> {
            judge();
            List<Heard> draws = all("draw");
            check("two draws, one after the other", draws.size() == 2 && draws.get(0).over <= draws.get(1).began + 2 && draws.get(1).over - released <= 3);
        });
        into.add(5, () -> script.log("SOUNDS RESULT: " + checks + " checks, " + failures + " failures"));
    }

    private static void rest() {
        script.addUntil(() -> { }, () -> ClientAbilityCooldowns.fractionRemaining(AbilityKey.HEARTWOOD, player().level().getGameTime()) <= 0.0f, 10);
    }

    /** One pull of so many ticks, and what follows it. */
    private static void draw(String name, int ticks, int after, Runnable judged) {
        script.add(ticks, () -> begin(name, true));
        script.add(after, () -> {
            released = clock;
            use(false);
        });
        script.add(4, () -> {
            judge();
            try {
                judged.run();
            } catch (java.util.NoSuchElementException missing) {
                check("something that should be heard is not", false);
            }
        });
    }

    private static void begin(String name, boolean down) {
        script.log("--- " + name);
        HEARD.clear();
        clock = 0;
        released = 0;
        use(down);
    }

    private static void use(boolean down) {
        Minecraft.getInstance().options.keyUse.setDown(down);
    }

    private static void listen() {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        for (Heard heard : HEARD) {
            if (heard.over >= 0) {
                continue;
            }
            boolean stopped = heard.sound instanceof TickableSoundInstance ticking && ticking.isStopped();
            if (stopped || clock > heard.began + 1 && !mc.getSoundManager().isActive(heard.sound)) {
                heard.over = clock;
                continue;
            }
            float reach = Math.max(1.0f, heard.sound.getVolume()) * heard.sound.getSound().getAttenuationDistance();
            double far = ear.distanceTo(new Vec3(heard.sound.getX(), heard.sound.getY(), heard.sound.getZ()));
            heard.loud.add(heard.sound.getVolume() * (float) Math.max(0.0, 1.0 - far / reach));
        }
    }

    private static void judge() {
        script.log("released in tick " + released);
        HEARD.stream().sorted(Comparator.comparingInt(heard -> heard.began)).forEach(heard -> script.log(String.format(Locale.ROOT, "TRACK %s %s from %d to %d pitch %.3f loud %s",
                heard.name, heard.sound.getSound().getLocation(), heard.began, heard.over, heard.sound.getPitch(),
                String.join(",", heard.loud.stream().map(value -> String.format(Locale.ROOT, "%.2f", value)).toList()))));
    }

    private static List<Heard> all(String name) {
        return HEARD.stream().filter(heard -> heard.name.equals(name)).toList();
    }

    private static Heard first(String name) {
        Optional<Heard> found = HEARD.stream().filter(heard -> heard.name.equals(name)).findFirst();
        return found.orElseThrow();
    }

    private static boolean one(String name) {
        return all(name).size() == 1;
    }

    private static boolean none(String name) {
        return all(name).isEmpty();
    }

    private static boolean stopsAtRelease(String name) {
        int late = first(name).over - released;
        return late >= 0 && late <= 3;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private static void check(String what, boolean holds) {
        checks++;
        if (!holds) {
            failures++;
        }
        script.log((holds ? "PASS " : "FAIL ") + what);
    }
}
