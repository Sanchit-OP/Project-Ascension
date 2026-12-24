package com.ascension.compat.sable.internal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** The client's side of {@link com.ascension.compat.sable.internal.ThrusterPlumes}, in a class of its own so that no server loads it. */
public final class PlumeSight {

    private PlumeSight() {
    }

    /** The mod told only players within so many blocks of a nozzle about its puffs; the same holds here. */
    public static boolean within(Vec3 nozzle, double range) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(nozzle) <= range * range;
    }
}
