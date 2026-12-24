package com.ascension.firstwindow.sky;

/**
 * Where the name stands: the left end, the top and the height of its capitals, in pixels of the window.
 */
public record Place(double x, double y, double height) {
    /** The capitals' width for a height of 1. */
    public static final double WIDTH = 1821.0 / 208.0;

    /** Above Earth's edge, in the middle: where it stands while loading. */
    public static Place centred(int width, int height) {
        double scale = Math.min(width / 1920.0, height / 1080.0);
        double capitals = 92 * scale;
        return new Place(width / 2.0 - capitals * WIDTH / 2, height - (1080 - 372) * scale, capitals);
    }

    public Place towards(Place other, double share) {
        return new Place(x + (other.x - x) * share, y + (other.y - y) * share, height + (other.height - height) * share);
    }
}
