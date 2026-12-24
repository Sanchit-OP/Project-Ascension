package com.ascension.combat.client.dev;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * A film taken by the game itself, one picture at a time. The world runs slowed down ({@code /tick rate}) while it is taken, so that every picture has time to
 * be written and still shows its own moment; played back at {@code perTick * 20} pictures a second it runs at the game's own speed.
 */
final class Film {

    static final int SLOW = 10;

    private static String name;
    private static int perTick;
    private static int ticks;
    private static int taken;

    private Film() {
    }

    static void roll(String film, int picturesPerTick) {
        name = film;
        perTick = picturesPerTick;
        ticks = 0;
        taken = 0;
    }

    /** What starts to sound while a film is taken, with its picture's number, for the log: the film gets its sound from this afterwards. Or null. */
    static String heard(PlaySoundEvent event) {
        if (name == null || event.getSound() == null || event.getName().startsWith("music") || event.getName().startsWith("ambient")) {
            return null;
        }
        return "HEARD " + name + " " + ticks * perTick + " " + event.getSound().getLocation();
    }

    static void cut() {
        name = null;
    }

    static void tick() {
        ticks++;
    }

    /** After each frame is drawn: takes it if it is the first one past the next moment due. */
    static void frame() {
        if (name == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double now = ticks + mc.getTimer().getGameTimeDeltaPartialTick(false);
        if (now * perTick >= taken) {
            Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "film-%s-%04d.png", name, (int) (now * perTick)), mc.getMainRenderTarget(), message -> { });
            taken = (int) (now * perTick) + 1;
        }
    }
}
