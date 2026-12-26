package com.ascension.compat.iris.internal;

/**
 * Where the camera was when a shadow map was drawn, as far as the map can tell.
 *
 * <p>Iris hangs the map on a grid: its middle is the grid point nearest to the camera, and it is looked up from there too. So a map
 * drawn a moment ago lies exactly right for as long as the camera's grid point is the same, however far it moved in between. What it
 * holds is what can throw a shadow into the view, so it is also good only while the view has hardly turned.
 */
record ShadowSight(long nanos, long gridX, long gridY, long gridZ, float lookX, float lookY, float lookZ) {

    /** The cosine of five degrees: at a hundred frames a second only a flick of the mouse turns further between two frames. */
    private static final float HARDLY_TURNED = 0.9962f;

    static ShadowSight at(long nanos, double x, double y, double z, float grid, float lookX, float lookY, float lookZ) {
        return new ShadowSight(nanos, point(x, grid), point(y, grid), point(z, grid), lookX, lookY, lookZ);
    }

    /** Rounded towards nought, as Iris's own remainder does. */
    private static long point(double at, float grid) {
        return (long) ((float) at / grid);
    }

    /** Whether the map drawn at this moment still serves a frame drawn at that one. */
    boolean serves(ShadowSight now, long goodFor) {
        return now.nanos - this.nanos < goodFor
                && now.gridX == this.gridX && now.gridY == this.gridY && now.gridZ == this.gridZ
                && now.lookX * this.lookX + now.lookY * this.lookY + now.lookZ * this.lookZ > HARDLY_TURNED;
    }
}
