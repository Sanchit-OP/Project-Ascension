package com.ascension.firstwindow.sky;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

/**
 * Every piece of OpenGL state {@link SkyPainter} changes, saved and put back.
 *
 * <p>Minecraft remembers what it last set and skips calls it believes are redundant, so a value left changed behind its
 * back shows up later as somebody else's broken picture.
 */
public final class GlState {
    private static final int[] SWITCHES = {GL32C.GL_BLEND, GL32C.GL_DEPTH_TEST, GL32C.GL_CULL_FACE, GL32C.GL_SCISSOR_TEST,
        GL32C.GL_FRAMEBUFFER_SRGB};

    private final int program = GL32C.glGetInteger(GL32C.GL_CURRENT_PROGRAM);
    private final int vertexArray = GL32C.glGetInteger(GL32C.GL_VERTEX_ARRAY_BINDING);
    private final int drawBuffer = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int readBuffer = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
    private final int activeTexture = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
    private final int[] viewport = new int[4];
    private final int[] mask = new int[4];
    private final int[] blend = {
        GL32C.glGetInteger(GL32C.GL_BLEND_SRC_RGB), GL32C.glGetInteger(GL32C.GL_BLEND_DST_RGB),
        GL32C.glGetInteger(GL32C.GL_BLEND_SRC_ALPHA), GL32C.glGetInteger(GL32C.GL_BLEND_DST_ALPHA)};
    private final boolean[] on = new boolean[SWITCHES.length];
    /** Sampler objects override a texture's own filtering; they exist from OpenGL 3.3. */
    private final boolean samplers = GL.getCapabilities().OpenGL33;
    private final int texture;
    private final int sampler;

    private GlState() {
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0);
        texture = GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D);
        sampler = samplers ? GL32C.glGetInteger(GL33C.GL_SAMPLER_BINDING) : 0;
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, viewport);
        GL32C.glGetIntegerv(GL32C.GL_COLOR_WRITEMASK, mask);
        for (int i = 0; i < SWITCHES.length; i++) {
            on[i] = GL32C.glIsEnabled(SWITCHES[i]);
        }
        if (sampler != 0) {
            GL33C.glBindSampler(0, 0);
        }
        GL32C.glDisable(GL32C.GL_FRAMEBUFFER_SRGB);
    }

    public static GlState save() {
        return new GlState();
    }

    public void restore() {
        for (int i = 0; i < SWITCHES.length; i++) {
            if (on[i]) {
                GL32C.glEnable(SWITCHES[i]);
            } else {
                GL32C.glDisable(SWITCHES[i]);
            }
        }
        GL32C.glBlendFuncSeparate(blend[0], blend[1], blend[2], blend[3]);
        GL32C.glColorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0);
        GL32C.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0);
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
        if (sampler != 0) {
            GL33C.glBindSampler(0, sampler);
        }
        GL32C.glActiveTexture(activeTexture);
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, drawBuffer);
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, readBuffer);
        GL32C.glBindVertexArray(vertexArray);
        GL32C.glUseProgram(program);
    }
}
