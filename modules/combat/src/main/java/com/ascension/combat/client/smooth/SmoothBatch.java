package com.ascension.combat.client.smooth;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.smooth.SmoothSheet.Piece;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

/**
 * Draws any number of pieces of one {@link SmoothSheet} in one draw call: pictures, turned pictures, lines, rings and
 * stretched plates, at any place, in the order they are added. Between {@link #begin} and {@link #end} nothing else may
 * draw; words come after.
 *
 * <p>Colours are ARGB. A {@code light} is added to what is under it instead of covering it, as a glow does.
 */
public final class SmoothBatch {

    private static final int WHITE = 0xFFFFFFFF;

    private static ShaderInstance shader;

    private final SmoothSheet sheet;
    private final Matrix4f pose;
    private final BufferBuilder corners;
    private final Piece line;
    private float strength = 1;

    private SmoothBatch(GuiGraphics graphics, SmoothSheet sheet) {
        if (shader == null) {
            throw new IllegalStateException("The smooth pages' shader did not load");
        }
        graphics.flush();
        this.sheet = sheet;
        this.pose = new Matrix4f(graphics.pose().last().pose());
        this.corners = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        this.line = sheet.piece("line");
    }

    /** For client/dev/PageChecks: from here on every page fails as it would without its shader. */
    public static void breakForCheck() {
        shader = null;
    }

    static void registerShader(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "smooth_page"), DefaultVertexFormat.POSITION_TEX_COLOR),
                    loaded -> shader = loaded);
        } catch (IOException e) {                        // the pages are then drawn the old way
            shader = null;
        }
    }

    /** Draws in the space {@code graphics} is in now. */
    public static SmoothBatch begin(GuiGraphics graphics, SmoothSheet sheet) {
        return new SmoothBatch(graphics, sheet);
    }

    /** Everything after this is this strong, 0 to 1: for a page that fades in. */
    public SmoothBatch strength(float strength) {
        this.strength = Mth.clamp(strength, 0, 1);
        return this;
    }

    public void end() {
        MeshData mesh = corners.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, sheet.picture());
        BufferUploader.drawWithShader(mesh);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------------------------- pictures

    /** A piece at its own size, its middle at {@code x, y}. */
    public void at(String name, float x, float y) {
        at(name, x, y, 1, WHITE);
    }

    public void at(String name, float x, float y, float scale, int argb) {
        Piece p = sheet.piece(name);
        quad(p, x - p.width() * scale / 2, y - p.height() * scale / 2, x + p.width() * scale / 2, y + p.height() * scale / 2,
                covering(argb));
    }

    /** A piece as light of this colour. */
    public void light(String name, float x, float y, float scale, int argb) {
        Piece p = sheet.piece(name);
        quad(p, x - p.width() * scale / 2, y - p.height() * scale / 2, x + p.width() * scale / 2, y + p.height() * scale / 2,
                adding(argb));
    }

    /** Part of a piece, in shares of its width and height, on this rectangle. */
    public void part(String name, float left, float top, float right, float bottom, float fromX, float fromY, float toX, float toY,
            int argb) {
        Piece p = sheet.piece(name);
        float w = p.u1() - p.u0();
        float h = p.v1() - p.v0();
        quad(new Piece(p.u0() + w * fromX, p.v0() + h * fromY, p.u0() + w * toX, p.v0() + h * toY, 0, 0), left, top, right, bottom,
                covering(argb));
    }

    /** A picture over this whole rectangle, cut at its sides or its top where the shapes differ. */
    public void cover(String name, float left, float top, float right, float bottom) {
        Piece p = sheet.piece(name);
        float share = Math.max((right - left) / p.width(), (bottom - top) / p.height());
        float wide = (right - left) / share / p.width();
        part(name, left, top, right, bottom, (1 - wide) / 2, 1 - (bottom - top) / share / p.height(), (1 + wide) / 2, 1, WHITE);
    }

    /** A piece turned about its middle, clockwise. */
    public void turned(String name, float x, float y, float scale, float degrees, int argb) {
        if (degrees == 0) {
            at(name, x, y, scale, argb);
            return;
        }
        Piece p = sheet.piece(name);
        float c = Mth.cos(degrees * Mth.DEG_TO_RAD) * scale;
        float s = Mth.sin(degrees * Mth.DEG_TO_RAD) * scale;
        float w = p.width() / 2;
        float h = p.height() / 2;
        int colour = covering(argb);
        corner(x - w * c + h * s, y - w * s - h * c, p.u0(), p.v0(), colour);
        corner(x - w * c - h * s, y - w * s + h * c, p.u0(), p.v1(), colour);
        corner(x + w * c - h * s, y + w * s + h * c, p.u1(), p.v1(), colour);
        corner(x + w * c + h * s, y + w * s - h * c, p.u1(), p.v0(), colour);
    }

    /** A piece whose corners keep their shape while its middle stretches; {@code corner}: their size in GUI pixels. */
    public void plate(String name, float left, float top, float right, float bottom, float corner, int argb) {
        Piece p = sheet.piece(name);
        int colour = covering(argb);
        float cu = (p.u1() - p.u0()) * corner / p.width();
        float cv = (p.v1() - p.v0()) * corner / p.height();
        float[] x = {left, left + corner, right - corner, right};
        float[] y = {top, top + corner, bottom - corner, bottom};
        float[] u = {p.u0(), p.u0() + cu, p.u1() - cu, p.u1()};
        float[] v = {p.v0(), p.v0() + cv, p.v1() - cv, p.v1()};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                corner(x[i], y[j], u[i], v[j], colour);
                corner(x[i], y[j + 1], u[i], v[j + 1], colour);
                corner(x[i + 1], y[j + 1], u[i + 1], v[j + 1], colour);
                corner(x[i + 1], y[j], u[i + 1], v[j], colour);
            }
        }
    }

    // ------------------------------------------------------------------------------------- lines

    /** A straight line with soft sides, one colour at its start and one at its end. */
    public void line(float x0, float y0, float x1, float y1, float width, int from, int to) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 1e-3f) {
            return;
        }
        float nx = -dy / length * width / 2;
        float ny = dx / length * width / 2;
        float u = (line.u0() + line.u1()) / 2;
        int start = covering(from);
        int end = covering(to);
        corner(x0 - nx, y0 - ny, u, line.v0(), start);
        corner(x0 + nx, y0 + ny, u, line.v1(), start);
        corner(x1 + nx, y1 + ny, u, line.v1(), end);
        corner(x1 - nx, y1 - ny, u, line.v0(), end);
    }

    /** Part of a circle, from one angle to another in degrees, 0 to the right, clockwise. */
    public void arc(float x, float y, float radius, float width, float from, float to, int argb) {
        int steps = Math.max(1, Mth.ceil((to - from) / 6));
        float u = (line.u0() + line.u1()) / 2;
        int colour = covering(argb);
        float inner = radius - width / 2;
        float outer = radius + width / 2;
        float c0 = Mth.cos(from * Mth.DEG_TO_RAD);
        float s0 = Mth.sin(from * Mth.DEG_TO_RAD);
        for (int i = 1; i <= steps; i++) {
            float a = (from + (to - from) * i / steps) * Mth.DEG_TO_RAD;
            float c1 = Mth.cos(a);
            float s1 = Mth.sin(a);
            corner(x + outer * c0, y + outer * s0, u, line.v0(), colour);
            corner(x + inner * c0, y + inner * s0, u, line.v1(), colour);
            corner(x + inner * c1, y + inner * s1, u, line.v1(), colour);
            corner(x + outer * c1, y + outer * s1, u, line.v0(), colour);
            c0 = c1;
            s0 = s1;
        }
    }

    // ------------------------------------------------------------------------------------- corners

    private void quad(Piece p, float left, float top, float right, float bottom, int colour) {
        corner(left, top, p.u0(), p.v0(), colour);
        corner(left, bottom, p.u0(), p.v1(), colour);
        corner(right, bottom, p.u1(), p.v1(), colour);
        corner(right, top, p.u1(), p.v0(), colour);
    }

    private void corner(float x, float y, float u, float v, int abgr) {
        corners.addVertex(pose, x, y, 0).setUv(u, v).setColor(abgr >> 16 & 255, abgr >> 8 & 255, abgr & 255, abgr >>> 24);
    }

    private int covering(int argb) {
        return multiplied(argb, 1);
    }

    /** No coverage at all: the colour is added to what is there. */
    private int adding(int argb) {
        return multiplied(argb, 0);
    }

    private int multiplied(int argb, float cover) {
        float a = (argb >>> 24) / 255f * strength;
        return Math.round(a * cover * 255) << 24 | Math.round((argb >> 16 & 255) * a) << 16 | Math.round((argb >> 8 & 255) * a) << 8
                | Math.round((argb & 255) * a);
    }
}
