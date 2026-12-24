package com.ascension.firstwindow.sky;

/**
 * What one frame of First Light shows.
 *
 * @param progress how far the light has come round Earth, 0 to 1
 * @param rise 0 while loading, 1 once the sun is up: the title screen's morning
 * @param up 0 looks at Earth, 1 looks up at the stars alone
 * @param seconds since the first window opened, for the stars
 * @param shown how much of the name can be seen, 0 to 1
 * @param name where the name stands; null for the middle of the window
 */
public record Frame(double progress, double rise, double up, double seconds, double shown, Place name) {
    private static final double SUNRISE_SECONDS = 2.8;

    public static Frame loading(double progress, double seconds) {
        return new Frame(progress, 0, 0, seconds, Math.min(1, seconds / 0.8), null);
    }

    /** How far the sun is up, {@code since} seconds after loading ended: at 0 the picture is the last loading frame. */
    public static double risen(double since) {
        return eased(since / SUNRISE_SECONDS);
    }

    /**
     * How much of the Mojang Studios logo shows, {@code since} seconds after Minecraft can draw: it comes, stands for two
     * seconds and leaves. When the light is nearly round it leaves at once, so that nobody ever waits for it.
     */
    public static double credit(double since, double progress) {
        double stands = Math.min(eased((since - 0.6) / 0.6), eased((3.9 - since) / 0.7));
        return Math.min(stands, eased((0.995 - progress) / 0.095));
    }

    /** Slow at both ends. */
    public static double eased(double share) {
        double t = Math.max(0, Math.min(1, share));
        return t * t * t * (t * (t * 6 - 15) + 10);
    }
}
