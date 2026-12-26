package com.ascension.compat.iris.internal;

import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Says for each frame whether the shadow map of an earlier one is kept (ADR-0046). Drawing thread only.
 *
 * <p>A pack that does more than draw in its shadow pass (it fills images with light, or runs programs of its own there) is left
 * alone: what it makes has to be there for every frame.
 */
public final class ShadowPace {

    private static final Logger LOGGER = LoggerFactory.getLogger(ShadowPace.class);

    private static WeakReference<Object> pipeline = new WeakReference<>(null);
    /** The pack's grid in blocks; 0 for a pack that is left alone. */
    private static float grid;
    private static ShadowSight drawn;
    private static boolean kept;

    private ShadowPace() {
    }

    /** A frame begins, and nothing has been cleared yet. */
    public static void frame(Object irisPipeline) {
        if (pipeline.get() != irisPipeline) {
            pipeline = new WeakReference<>(irisPipeline);
            grid = gridOf(irisPipeline);
            drawn = null;
        }
        long goodFor = IrisCompatConfig.goodFor();
        if (grid <= 0.0f || goodFor == 0L) {
            kept = false;
            return;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 at = camera.getPosition();
        Vector3f look = camera.getLookVector();
        ShadowSight now = ShadowSight.at(System.nanoTime(), at.x, at.y, at.z, grid, look.x, look.y, look.z);
        kept = drawn != null && drawn.serves(now, goodFor);
        if (!kept) {
            drawn = now;
        }
    }

    /** Whether this frame uses the map that is there, so that it is neither cleared nor drawn. */
    public static boolean kept() {
        return kept;
    }

    private static float gridOf(Object irisPipeline) {
        try {
            if (anything(irisPipeline, "clearImages") || anything(irisPipeline, "shadowComputes")) {
                return 0.0f;
            }
            Object directives = read(irisPipeline, "shadowDirectives");
            return (float) directives.getClass().getMethod("getIntervalSize").invoke(directives);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("This Iris is built differently ({}): shadows are drawn for every frame, as it does by itself", e.toString());
            return 0.0f;
        }
    }

    private static boolean anything(Object from, String field) throws ReflectiveOperationException {
        Object array = read(from, field);
        for (int i = 0; array != null && i < Array.getLength(array); i++) {
            if (Array.get(array, i) != null) {
                return true;
            }
        }
        return false;
    }

    private static Object read(Object from, String name) throws ReflectiveOperationException {
        Field field = from.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }
}
