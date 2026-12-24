package com.ascension.worlds.client.dev;

import com.ascension.worlds.AscensionWorlds;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

/**
 * A development aid of {@link ShaderLab}: for one frame, what the graphics card is set to when our worlds in space are drawn, and how many
 * pixels that lit. For a picture that stays black it tells "drawn, but not let through" from "drawn, and painted over later". And over many
 * frames, what drawing them costs, the processor's time and the graphics card's: a whole frame's time swings by more than that.
 */
@EventBusSubscriber(modid = AscensionWorlds.MOD_ID, value = Dist.CLIENT)
final class DrawProbe {

    private static String wanted;

    private static final int FRAMES = 400;
    private static String timing;
    private static int frame;
    private static long began;
    private static final long[] PROCESSOR = new long[FRAMES];
    private static final int[] MARKS = new int[2 * FRAMES];

    private DrawProbe() {
    }

    static void next(String name) {
        wanted = name;
    }

    static void time(String name) {
        GL15.glGenQueries(MARKS);
        frame = 0;
        timing = name;
    }

    static boolean busy() {
        return timing != null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(RenderLevelStageEvent event) {
        look(event, "before");
        if (timing != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            GL33.glQueryCounter(MARKS[2 * frame], GL33.GL_TIMESTAMP);
            began = System.nanoTime();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void after(RenderLevelStageEvent event) {
        if (timing != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            PROCESSOR[frame] = System.nanoTime() - began;
            GL33.glQueryCounter(MARKS[2 * frame + 1], GL33.GL_TIMESTAMP);
            if (++frame == FRAMES) {
                report();
            }
        }
        look(event, "after");
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            wanted = null;
        }
    }

    private static void report() {
        long[] card = new long[FRAMES];
        for (int i = 0; i < FRAMES; i++) {
            card[i] = GL33.glGetQueryObjecti64(MARKS[2 * i + 1], GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(MARKS[2 * i], GL15.GL_QUERY_RESULT);
        }
        GL15.glDeleteQueries(MARKS);
        System.out.println(String.format(Locale.ROOT, "[draw-probe] cost %s: processor %.0f us (slow frames %.0f), graphics card %.0f us (%.0f)",
                timing, at(PROCESSOR, 0.5), at(PROCESSOR, 0.95), at(card, 0.5), at(card, 0.95)));
        timing = null;
    }

    private static double at(long[] nanos, double part) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        return sorted[(int) (part * (sorted.length - 1))] / 1000.0;
    }

    private static void look(RenderLevelStageEvent event, String when) {
        boolean ours = event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (wanted == null || !ours && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        int width = Minecraft.getInstance().getWindow().getWidth();
        int height = Minecraft.getInstance().getWindow().getHeight();
        int[] mask = new int[4];
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, mask);
        int[] port = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, port);
        float[] depth = new float[1];
        GL11.glReadPixels(width / 2, height / 2, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depth);
        System.out.println(String.format(Locale.ROOT,
                "[draw-probe] %s %s %s: lit %d, into %d (main %d), depth test %b func %x mask %b middle %.6f, colours %d%d%d%d, blend %b %x %x, cull %b, "
                        + "scissor %b, stencil %b, port %d %d %d %d, error %x, camera %s",
                wanted, event.getStage(), when, lit(width, height), GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING),
                Minecraft.getInstance().getMainRenderTarget().frameBufferId, GL11.glIsEnabled(GL11.GL_DEPTH_TEST), GL11.glGetInteger(GL11.GL_DEPTH_FUNC),
                GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK), depth[0], mask[0], mask[1], mask[2], mask[3], GL11.glIsEnabled(GL11.GL_BLEND),
                GL11.glGetInteger(GL11.GL_BLEND_SRC), GL11.glGetInteger(GL11.GL_BLEND_DST), GL11.glIsEnabled(GL11.GL_CULL_FACE),
                GL11.glIsEnabled(GL11.GL_SCISSOR_TEST), GL11.glIsEnabled(GL11.GL_STENCIL_TEST), port[0], port[1], port[2], port[3], GL11.glGetError(),
                event.getCamera().getPosition()));
    }

    /** How many pixels are brighter than any clear colour of a world without a sky. */
    private static int lit(int width, int height) {
        IntBuffer pixels = MemoryUtil.memAllocInt(width * height);
        try {
            GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            int lit = 0;
            for (int i = 0; i < width * height; i++) {
                int pixel = pixels.get(i);
                lit += (pixel & 0xFF) + (pixel >> 8 & 0xFF) + (pixel >> 16 & 0xFF) > 60 ? 1 : 0;
            }
            return lit;
        } finally {
            MemoryUtil.memFree(pixels);
        }
    }
}
